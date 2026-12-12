package com.example.gtalauncher;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.documentfile.provider.DocumentFile;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {

    static final String GAME_PACKAGE = "com.thegwchr.fuzzy";
    static final String GAME_ACTIVITY = "com.thegwchr.fuzzy.GTAVNativeActivity";
    static final int PICK_FOLDER = 1;

    WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);

        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("gta5launcher".equals(u.getScheme())) {
                    launchGame();
                    return true;
                }
                return false;
            }
        });
        web.loadUrl("file:///android_asset/index.html");
    }

    class Bridge {
        @JavascriptInterface
        public void pickFolder() {
            runOnUiThread(new Runnable() {
                public void run() {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                    startActivityForResult(i, PICK_FOLDER);
                }
            });
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_FOLDER || res != RESULT_OK || data == null) return;

        Uri uri = data.getData();
        getContentResolver().takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);

        DocumentFile dir = DocumentFile.fromTreeUri(this, uri);
        JSONArray names = new JSONArray();
        for (DocumentFile f : dir.listFiles()) {
            names.put(f.getName());
        }
        String js = "window.onFolderPicked(" + JSONObject.quote(dir.getName())
                + "," + names.toString() + ")";
        web.evaluateJavascript(js, null);
    }

    void launchGame() {
        try {
            // Пробуем запустить саму игру напрямую
            Intent i = new Intent();
            i.setClassName(GAME_PACKAGE, GAME_ACTIVITY);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            // Не вышло: показываем причину и открываем лаунчер порта
            Toast.makeText(this, "Прямой запуск не удался: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
            Intent fallback = getPackageManager().getLaunchIntentForPackage(GAME_PACKAGE);
            if (fallback != null) {
                startActivity(fallback);
            }
        }
    }
}
        
