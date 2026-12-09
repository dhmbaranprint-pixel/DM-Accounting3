package ir.baranprint.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient.FileChooserParams;
import android.view.Window;
import android.view.WindowManager;
import android.view.View;
import android.widget.FrameLayout;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import android.os.Build;
import android.graphics.Color;
import android.provider.MediaStore;
import android.util.Base64;
import org.json.JSONObject;
import java.io.OutputStream;
import java.io.File;
import java.io.FileOutputStream;

public class MainActivity extends Activity {
    private static final int FILE_CHOOSER_REQUEST = 4107;
    private WebView web;
    private SQLiteStore store;
    private ValueCallback<Uri[]> filePathCallback;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        final int barColor = Color.rgb(23, 107, 87);
        final Window window = getWindow();
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }

        store = new SQLiteStore(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(barColor);
        web = new WebView(this);
        web.setBackgroundColor(Color.WHITE);

        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);

        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(
                WebView view,
                ValueCallback<Uri[]> callback,
                FileChooserParams params
            ) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                try {
                    Intent intent = params != null ? params.createIntent() : null;
                    if (intent == null) {
                        intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("image/*");
                    }
                    Intent chooser = Intent.createChooser(intent, "انتخاب تصویر");
                    startActivityForResult(chooser, FILE_CHOOSER_REQUEST);
                    return true;
                } catch (Exception error) {
                    filePathCallback = null;
                    callback.onReceiveValue(null);
                    return false;
                }
            }
        });

        root.addView(web, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));
        setContentView(root);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, root);
        if (controller != null) {
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }

        // Apply system-bar insets to the native container, not the WebView.
        // This keeps fixed/sticky HTML headers below the Android status bar.
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() |
                WindowInsetsCompat.Type.displayCutout()
            );
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
        web.loadUrl("file:///android_asset/www/index.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && filePathCallback != null) {
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[] { data.getData() };
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    private class Bridge {
        @JavascriptInterface
        public String dbCall(String op, String table, String value) {
            try {
                return store.call(op, table, value);
            } catch (Exception e) {
                try {
                    JSONObject err = new JSONObject();
                    err.put("__error", e.getMessage() == null ? "خطای پایگاه داده" : e.getMessage());
                    return err.toString();
                } catch (Exception ignored) {
                    return "null";
                }
            }
        }

        @JavascriptInterface
        public String savePdf(String filename, String base64, boolean share) {
            Uri savedUri = null;
            String safe = filename == null ? "document.pdf" : filename;
            safe = safe.replaceAll("[^\\p{L}\\p{N}._ -]", "_").trim();
            if (safe.isEmpty()) safe = "document.pdf";
            if (!safe.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")) safe += ".pdf";

            try {
                if (base64 == null || base64.trim().isEmpty()) throw new Exception("محتوای PDF خالی است.");
                byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
                if (bytes.length < 8 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D' || bytes[3] != 'F') {
                    throw new Exception("ساختار فایل PDF معتبر نیست.");
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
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
                        if (getContentResolver().update(pending, ready, null, null) < 1) {
                            throw new Exception("ثبت نهایی فایل در پوشه دانلودها ناموفق بود.");
                        }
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
                    if (!file.exists() || file.length() == 0) throw new Exception("فایل PDF روی حافظه ذخیره نشد.");
                    savedUri = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".provider", file);
                }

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
                JSONObject result = new JSONObject();
                result.put("ok", true);
                result.put("uri", String.valueOf(savedUri));
                result.put("bytes", bytes.length);
                return result.toString();
            } catch (Exception e) {
                try {
                    JSONObject result = new JSONObject();
                    result.put("ok", false);
                    result.put("error", e.getMessage() == null ? "ذخیره PDF ناموفق بود." : e.getMessage());
                    return result.toString();
                } catch (Exception ignored) {
                    return "{\"ok\":false,\"error\":\"ذخیره PDF ناموفق بود.\"}";
                }
            }
        }
    }

    @Override
    public void onBackPressed() {
        new AlertDialog.Builder(this)
            .setTitle("خروج از برنامه")
            .setMessage("آیا می‌خواهید از برنامه خارج شوید؟")
            .setNegativeButton("ادامه کار", (dialog, which) -> dialog.dismiss())
            .setPositiveButton("خروج", (dialog, which) -> finish())
            .setCancelable(true)
            .show();
    }

    @Override
    protected void onDestroy() {
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        if (web != null) {
            web.destroy();
            web = null;
        }
        if (store != null) store.close();
        super.onDestroy();
    }
}
