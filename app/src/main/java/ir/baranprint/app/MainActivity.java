package ir.baranprint.app;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.view.Window;
import android.view.WindowManager;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import android.os.Build;
import android.graphics.Color;
import android.provider.MediaStore;
import android.util.Base64;
import org.json.JSONObject;
import java.io.OutputStream;
import java.io.File;
import java.io.FileOutputStream;

public class MainActivity extends Activity {
    private WebView web;
    private SQLiteStore store;
    private Uri lastPdfUri;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        // Keep Android's system notification/status bar visible; the WebView starts below it.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(Color.rgb(23, 107, 87));
            getWindow().setNavigationBarColor(Color.rgb(23, 107, 87));
            getWindow().getDecorView().setSystemUiVisibility(0);
        }
        store = new SQLiteStore(this);
        web = new WebView(this); web.setBackgroundColor(0xFFF5F7F8);
        WebSettings s=web.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setAllowFileAccess(true); s.setAllowContentAccess(true);
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        web.setWebViewClient(new WebViewClient()); web.setWebChromeClient(new WebChromeClient()); setContentView(web);
        web.loadUrl("file:///android_asset/www/index.html");
    }
    private class Bridge {
        @JavascriptInterface public String dbCall(String op,String table,String value) {
            try { return store.call(op,table,value); } catch(Exception e) { try { JSONObject err=new JSONObject(); err.put("__error",e.getMessage()); return err.toString(); } catch(Exception ignored) { return "null"; } }
        }
        @JavascriptInterface public String savePdf(String filename,String base64,boolean share) {
            Uri savedUri = null;
            String safe = filename == null ? "document.pdf" : filename.replaceAll("[^\\p{L}\\p{N}._ -]", "_");
            if (!safe.toLowerCase().endsWith(".pdf")) safe += ".pdf";
            try {
                byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Downloads.DISPLAY_NAME, safe);
                    values.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
                    values.put(MediaStore.Downloads.RELATIVE_PATH, "Download/DM Accounting");
                    values.put(MediaStore.Downloads.IS_PENDING, 1);
                    Uri pending = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                    if (pending == null) throw new Exception("ساخت فایل در پوشه دانلودها ممکن نشد.");
                    try {
                        OutputStream stream = getContentResolver().openOutputStream(pending, "w");
                        if (stream == null) throw new Exception("مسیر نوشتن فایل PDF باز نشد.");
                        try (OutputStream out = stream) { out.write(bytes); out.flush(); }
                        ContentValues ready = new ContentValues();
                        ready.put(MediaStore.Downloads.IS_PENDING, 0);
                        getContentResolver().update(pending, ready, null, null);
                        savedUri = pending;
                    } catch (Exception writeError) {
                        getContentResolver().delete(pending, null, null);
                        throw writeError;
                    }
                } else {
                    File dir = getExternalFilesDir("Documents");
                    if (dir == null) throw new Exception("پوشه ذخیره‌سازی برنامه در دسترس نیست.");
                    if (!dir.exists() && !dir.mkdirs()) throw new Exception("ساخت پوشه ذخیره‌سازی ناموفق بود.");
                    File file = new File(dir, safe);
                    try (FileOutputStream out = new FileOutputStream(file)) { out.write(bytes); out.flush(); }
                    savedUri = FileProvider.getUriForFile(MainActivity.this, getPackageName()+".provider", file);
                }
                lastPdfUri = savedUri;
                if (share && savedUri != null) {
                    final Uri shareUri = savedUri;
                    runOnUiThread(() -> {
                        Intent intent = new Intent(Intent.ACTION_SEND);
                        intent.setType("application/pdf");
                        intent.putExtra(Intent.EXTRA_STREAM, shareUri);
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(intent, "اشتراک‌گذاری PDF"));
                    });
                }
                JSONObject result = new JSONObject(); result.put("ok", true); result.put("uri", String.valueOf(savedUri)); return result.toString();
            } catch (Exception e) {
                try { JSONObject result = new JSONObject(); result.put("ok", false); result.put("error", e.getMessage() == null ? "ذخیره PDF ناموفق بود." : e.getMessage()); return result.toString(); }
                catch (Exception ignored) { return "{\"ok\":false,\"error\":\"ذخیره PDF ناموفق بود.\"}"; }
            }
        }
    }
    @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override protected void onDestroy(){if(web!=null){web.destroy();web=null;}if(store!=null)store.close();super.onDestroy();}
}
