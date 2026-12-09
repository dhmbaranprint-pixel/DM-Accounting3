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
            try {
                byte[] bytes=Base64.decode(base64,Base64.DEFAULT); String safe=filename.replaceAll("[^\\p{L}\\p{N}._ -]","_");
                if(!safe.toLowerCase().endsWith(".pdf"))safe += ".pdf";
                if(Build.VERSION.SDK_INT>=29){ ContentValues v=new ContentValues();v.put(MediaStore.Downloads.DISPLAY_NAME,safe);v.put(MediaStore.Downloads.MIME_TYPE,"application/pdf");v.put(MediaStore.Downloads.RELATIVE_PATH,"Download/DM Accounting");v.put(MediaStore.Downloads.IS_PENDING,1);Uri uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new Exception("ایجاد فایل در دانلودها ناموفق بود");try(OutputStream out=getContentResolver().openOutputStream(uri)){out.write(bytes);}v.clear();v.put(MediaStore.Downloads.IS_PENDING,0);getContentResolver().update(uri,v,null,null);lastPdfUri=uri;
                } else { File dir=getExternalFilesDir("Documents");File f=new File(dir,safe);try(FileOutputStream out=new FileOutputStream(f)){out.write(bytes);}lastPdfUri=FileProvider.getUriForFile(MainActivity.this,getPackageName()+".provider",f); }
                if(share && lastPdfUri!=null){final Uri shareUri=lastPdfUri;runOnUiThread(()->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("application/pdf");i.putExtra(Intent.EXTRA_STREAM,shareUri);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"اشتراک‌گذاری PDF"));});}
                JSONObject result=new JSONObject();result.put("ok",true);result.put("uri",String.valueOf(lastPdfUri));return result.toString();
            } catch(Exception e){try{JSONObject r=new JSONObject();r.put("ok",false);r.put("error",e.getMessage());return r.toString();}catch(Exception ignored){return "{\"ok\":false}";}}
        }
    }
    @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override protected void onDestroy(){if(web!=null){web.destroy();web=null;}if(store!=null)store.close();super.onDestroy();}
}
