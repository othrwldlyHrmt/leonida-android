package app.leonida.fieldmanual;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

/** Shows the bundled guide in a WebView. Pages load from a private https address answered from the APK. */
public class MainActivity extends Activity {
    /* Android reserves this host name for serving app files; nothing is fetched from the internet. */
    private static final String HOST = "appassets.androidplatform.net";
    private static final String START = "https://" + HOST + "/index.html";
    private static final int PICK_FILES = 1;
    private static final int SAVE_FILE = 2;
    private static final String PENDING = "pending-backup.json";

    private WebView web;
    private ValueCallback<Uri[]> fileCallback;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(getResources().getColor(R.color.night));
        setContentView(web, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setUseWideViewPort(true);

        web.addJavascriptInterface(new Bridge(), "LeonidaApp");
        web.setWebViewClient(new LocalClient());
        web.setWebChromeClient(new Chooser());

        if (state == null || web.restoreState(state) == null) web.loadUrl(START);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        web.saveState(state);
    }

    @Override
    protected void onPause() {
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    private final class LocalClient extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri url = request.getUrl();
            String scheme = url.getScheme();
            if (!"http".equals(scheme) && !"https".equals(scheme)) return null;   // data: and blob:
            if (!HOST.equals(url.getHost())) return missing();                    // never go online
            String name = WebPaths.asset(url.getPath());
            if (name == null) return missing();
            try {
                InputStream in = getAssets().open(name);
                String mime = WebPaths.mime(name);
                Map<String, String> headers = new HashMap<String, String>();
                headers.put("Cache-Control", "no-cache");
                return new WebResourceResponse(mime, WebPaths.isText(mime) ? "utf-8" : null, 200, "OK", headers, in);
            } catch (IOException e) {
                return missing();
            }
        }

        /* No @Override: Android 7 added this form, after the API 23 library the build compiles against. */
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri url = request.getUrl();
            if ("https".equals(url.getScheme()) && HOST.equals(url.getHost())) return false;
            if ("http".equals(url.getScheme()) || "https".equals(url.getScheme())) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, url));          // open links in the browser
                } catch (ActivityNotFoundException e) {
                    toast("No browser app found.");
                }
            }
            return true;
        }

        private WebResourceResponse missing() {
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                    new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
        }
    }

    /** Also provides the page's alert and confirm boxes, which need a WebChromeClient. */
    private final class Chooser extends WebChromeClient {
        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
            if (fileCallback != null) fileCallback.onReceiveValue(null);
            fileCallback = callback;
            boolean images = false;
            for (String type : params.getAcceptTypes()) images |= type.startsWith("image/");
            Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType(images ? "image/*" : "*/*");
            pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
            try {
                startActivityForResult(pick, PICK_FILES);
            } catch (ActivityNotFoundException e) {
                fileCallback = null;
                toast("No file picker found.");
                return false;
            }
            return true;
        }
    }

    /** Called from the page. Only bundled pages are ever loaded, so no outside site can reach this. */
    private final class Bridge {
        @JavascriptInterface
        public void saveFile(final String name, final String text) {
            try {
                OutputStream out = new FileOutputStream(new File(getCacheDir(), PENDING));
                try { out.write(text.getBytes("UTF-8")); } finally { out.close(); }
            } catch (IOException e) {
                toast("Could not prepare the backup.");
                return;
            }
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    save.addCategory(Intent.CATEGORY_OPENABLE);
                    save.setType("application/json");
                    save.putExtra(Intent.EXTRA_TITLE, name);
                    try {
                        startActivityForResult(save, SAVE_FILE);
                    } catch (ActivityNotFoundException e) {
                        toast("No file manager found.");
                    }
                }
            });
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK_FILES && fileCallback != null) {
            fileCallback.onReceiveValue(result == RESULT_OK ? chosen(data) : null);
            fileCallback = null;
        } else if (request == SAVE_FILE && result == RESULT_OK && data != null && data.getData() != null) {
            copyBackup(data.getData());
        }
    }

    private static Uri[] chosen(Intent data) {
        if (data == null) return null;
        ClipData many = data.getClipData();
        if (many != null) {
            Uri[] uris = new Uri[many.getItemCount()];
            for (int i = 0; i < uris.length; i++) uris[i] = many.getItemAt(i).getUri();
            return uris;
        }
        return data.getData() == null ? null : new Uri[] { data.getData() };
    }

    private void copyBackup(Uri target) {
        try {
            InputStream in = new FileInputStream(new File(getCacheDir(), PENDING));
            try {
                OutputStream out = getContentResolver().openOutputStream(target, "wt");
                if (out == null) throw new IOException("no output");
                try {
                    byte[] buffer = new byte[8192];
                    for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
                } finally { out.close(); }
            } finally { in.close(); }
            toast("Backup saved.");
        } catch (Exception e) {
            toast("Could not save the backup.");
        }
    }

    private void toast(final String message) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
