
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
import android.database.Cursor;
import android.provider.ContactsContract;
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
    private static final int CONTACT_PICK_REQUEST = 4108;

    private WebView web;
    private FrameLayout rootContainer;
    private SQLiteStore store;
    private ValueCallback<Uri[]> filePathCallback;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);

        requestWindowFeature(Window.FEATURE_NO_TITLE);

        final int barColor = Color.rgb(23, 107, 87);
        final Window window = getWindow();

        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        );

        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }

        store = new SQLiteStore(this);

        FrameLayout root = new FrameLayout(this);
        rootContainer = root;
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

        // مدیریت لینک‌های تلفن و باز کردن شماره‌گیر اندروید
        web.setWebViewClient(new WebViewClient() {

            @Override
            public boolean shouldOverrideUrlLoading(
                    WebView view,
                    String url
            ) {
                if (url != null &&
                    url.toLowerCase().startsWith("tel:")) {

                    try {
                        Intent dial = new Intent(
                            Intent.ACTION_DIAL,
                            Uri.parse(url)
                        );
                        startActivity(dial);
                    } catch (Exception ignored) {
                    }

                    return true;
                }

                return false;
            }

            @Override
            public boolean shouldOverrideUrlLoading(
                    WebView view,
                    android.webkit.WebResourceRequest request
            ) {
                Uri uri = request == null
                    ? null
                    : request.getUrl();

                if (uri != null &&
                    "tel".equalsIgnoreCase(uri.getScheme())) {

                    try {
                        Intent dial = new Intent(
                            Intent.ACTION_DIAL,
                            uri
                        );
                        startActivity(dial);
                    } catch (Exception ignored) {
                    }

                    return true;
                }

                return false;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {

            @Override
            public boolean onShowFileChooser(
                    WebView view,
                    ValueCallback<Uri[]> callback,
                    FileChooserParams params
            ) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }

                filePathCallback = callback;

                try {
                    Intent intent = params != null
                        ? params.createIntent()
                        : null;

                    if (intent == null) {
                        intent = new Intent(
                            Intent.ACTION_OPEN_DOCUMENT
                        );
                        intent.addCategory(
                            Intent.CATEGORY_OPENABLE
                        );
                        intent.setType("image/*");
                    }

                    Intent chooser = Intent.createChooser(
                        intent,
                        "انتخاب تصویر"
                    );

                    startActivityForResult(
                        chooser,
                        FILE_CHOOSER_REQUEST
                    );

                    return true;

                } catch (Exception error) {
                    filePathCallback = null;
                    callback.onReceiveValue(null);
                    return false;
                }
            }
        });

        root.addView(
            web,
            new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        );

        setContentView(root);

        WindowInsetsControllerCompat controller =
            WindowCompat.getInsetsController(window, root);

        if (controller != null) {
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }

        // اعمال فاصله نوارهای سیستمی اندروید
        ViewCompat.setOnApplyWindowInsetsListener(
            root,
            (view, insets) -> {

                androidx.core.graphics.Insets safe =
                    insets.getInsets(
                        WindowInsetsCompat.Type.systemBars() |
                        WindowInsetsCompat.Type.displayCutout()
                    );

                view.setPadding(
                    safe.left,
                    safe.top,
                    safe.right,
                    safe.bottom
                );

                return insets;
            }
        );

        ViewCompat.requestApplyInsets(root);

        web.loadUrl("file:///android_asset/www/index.html");
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data
    ) {
        super.onActivityResult(
            requestCode,
            resultCode,
            data
        );

        // دریافت اطلاعات مخاطب انتخاب‌شده
        if (requestCode == CONTACT_PICK_REQUEST) {

            if (resultCode == RESULT_OK &&
                data != null &&
                data.getData() != null) {

                Cursor cursor = null;

                try {
                    cursor = getContentResolver().query(
                        data.getData(),
                        new String[] {
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER
                        },
                        null,
                        null,
                        null
                    );

                    if (cursor != null && cursor.moveToFirst()) {

                        String contactName = cursor.getString(0);
                        String contactPhone = cursor.getString(1);

                        final String jsName = JSONObject.quote(
                            contactName == null ? "" : contactName
                        );

                        final String jsPhone = JSONObject.quote(
                            contactPhone == null ? "" : contactPhone
                        );

                        runOnUiThread(() ->
                            web.evaluateJavascript(
                                "window.onAndroidContactPicked && " +
                                "window.onAndroidContactPicked(" +
                                jsName + "," + jsPhone + ")",
                                null
                            )
                        );
                    }

                } catch (Exception error) {

                    runOnUiThread(() ->
                        web.evaluateJavascript(
                            "window.alert('خواندن اطلاعات مخاطب ناموفق بود.')",
                            null
                        )
                    );

                } finally {
                    if (cursor != null) {
                        cursor.close();
                    }
                }
            }

            return;
        }

        // دریافت نتیجه انتخاب فایل یا تصویر
        if (requestCode == FILE_CHOOSER_REQUEST &&
            filePathCallback != null) {

            Uri[] results = null;

            if (resultCode == RESULT_OK && data != null) {

                if (data.getClipData() != null) {

                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];

                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData()
                            .getItemAt(i)
                            .getUri();
                    }

                } else if (data.getData() != null) {

                    results = new Uri[] {
                        data.getData()
                    };
                }
            }

            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    // ساخت فایل و باز کردن پنجره اشتراک‌گذاری اندروید
    private String shareBytes(
            String filename,
            String mimeType,
            String base64
    ) {
        try {
            String safe = filename == null
                ? "DM-Accounting-file"
                : filename;

            safe = safe.replaceAll(
                "[^\\p{L}\\p{N}._ -]",
                "_"
            ).trim();

            if (safe.isEmpty()) {
                safe = "DM-Accounting-file";
            }

            if (base64 == null || base64.trim().isEmpty()) {
                throw new Exception("محتوای فایل خالی است.");
            }

            byte[] bytes = Base64.decode(
                base64,
                Base64.DEFAULT
            );

            if (bytes.length == 0) {
                throw new Exception("فایل قابل ارسال خالی است.");
            }

            File dir = getExternalFilesDir("Documents");

            if (dir == null) {
                throw new Exception(
                    "پوشه موقت ارسال فایل در دسترس نیست."
                );
            }

            if (!dir.exists() && !dir.mkdirs()) {
                throw new Exception(
                    "ساخت پوشه موقت فایل ناموفق بود."
                );
            }

            File file = new File(dir, safe);

            try (FileOutputStream out =
                    new FileOutputStream(file, false)) {

                out.write(bytes);
                out.flush();
            }

            if (!file.exists() || file.length() == 0) {
                throw new Exception(
                    "ساخت فایل برای ارسال ناموفق بود."
                );
            }

            Uri uri = FileProvider.getUriForFile(
                this,
                getPackageName() + ".provider",
                file
            );

            String type = (
                mimeType == null ||
                mimeType.trim().isEmpty()
            )
                ? "application/octet-stream"
                : mimeType;

            runOnUiThread(() -> {

                try {
                    Intent intent = new Intent(
                        Intent.ACTION_SEND
                    );

                    intent.setType(type);
                    intent.putExtra(
                        Intent.EXTRA_STREAM,
                        uri
                    );

                    intent.addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    );

                    startActivity(
                        Intent.createChooser(
                            intent,
                            "ارسال فایل"
                        )
                    );

                } catch (Exception launchError) {

                    android.util.Log.e(
                        "DMAccounting",
                        "Unable to open Android share chooser",
                        launchError
                    );
                }
            });

            JSONObject result = new JSONObject();
            result.put("ok", true);
            result.put("name", safe);
            result.put("bytes", bytes.length);

            return result.toString();

        } catch (Exception e) {

            try {
                JSONObject result = new JSONObject();

                result.put("ok", false);

                result.put(
                    "error",
                    e.getMessage() == null
                        ? "ارسال فایل ناموفق بود."
                        : e.getMessage()
                );

                return result.toString();

            } catch (Exception ignored) {
                return "{\"ok\":false,\"error\":\"ارسال فایل ناموفق بود.\"}";
            }
        }
    }

    private class Bridge {

        // باز کردن انتخاب‌گر مخاطبین گوشی
        @JavascriptInterface
        public void pickContact() {

            runOnUiThread(() -> {

                try {
                    Intent pick = new Intent(
                        Intent.ACTION_PICK,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                    );

                    startActivityForResult(
                        pick,
                        CONTACT_PICK_REQUEST
                    );

                } catch (Exception error) {

                    web.evaluateJavascript(
                        "window.alert('برنامه مخاطبین در دسترس نیست.')",
                        null
                    );
                }
            });
        }

        @JavascriptInterface
        public String dbCall(
                String op,
                String table,
                String value
        ) {
            try {
                return store.call(op, table, value);

            } catch (Exception e) {

                try {
                    JSONObject err = new JSONObject();

                    err.put(
                        "__error",
                        e.getMessage() == null
                            ? "خطای پایگاه داده"
                            : e.getMessage()
                    );

                    return err.toString();

                } catch (Exception ignored) {
                    return "null";
                }
            }
        }

        @JavascriptInterface
        public String savePdf(
                String filename,
                String base64,
                boolean share
        ) {
            // فایل PDF فقط اشتراک‌گذاری می‌شود.
            return shareBytes(
                filename,
                "application/pdf",
                base64
            );
        }

        @JavascriptInterface
        public String shareFile(
                String filename,
                String mimeType,
                String base64
        ) {
            return shareBytes(
                filename,
                mimeType,
                base64
            );
        }

        @JavascriptInterface
        public void setSystemBarColor(String hexColor) {

            try {
                final int color = Color.parseColor(
                    hexColor == null ? "#176b57" : hexColor
                );

                runOnUiThread(() -> {

                    Window window = getWindow();

                    if (rootContainer != null) {
                        rootContainer.setBackgroundColor(color);
                    }

                    window.setStatusBarColor(color);
                    window.setNavigationBarColor(color);

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        window.setStatusBarContrastEnforced(false);
                        window.setNavigationBarContrastEnforced(false);
                    }

                    int brightness = (
                        Color.red(color) * 299 +
                        Color.green(color) * 587 +
                        Color.blue(color) * 114
                    ) / 1000;

                    WindowInsetsControllerCompat controller =
                        WindowCompat.getInsetsController(
                            window,
                            rootContainer
                        );

                    if (controller != null) {

                        boolean darkIcons = brightness >= 160;

                        controller.setAppearanceLightStatusBars(
                            darkIcons
                        );

                        controller.setAppearanceLightNavigationBars(
                            darkIcons
                        );
                    }
                });

            } catch (Exception e) {

                android.util.Log.w(
                    "DMAccounting",
                    "Invalid system bar color",
                    e
                );
            }
        }
    }

    @Override
    public void onBackPressed() {

        new AlertDialog.Builder(this)
            .setTitle("خروج از برنامه")
            .setMessage("آیا می‌خواهید از برنامه خارج شوید؟")
            .setNegativeButton(
                "ادامه کار",
                (dialog, which) -> dialog.dismiss()
            )
            .setPositiveButton(
                "خروج",
                (dialog, which) -> finish()
            )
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

        if (store != null) {
            store.close();
        }

        super.onDestroy();
    }
}
