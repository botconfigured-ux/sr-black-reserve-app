package com.srblackreserve.autotrade;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONObject;

public class MainActivity extends Activity {
    static final String BASE = BuildConfigBase.URL;
    static final int RQ_LOGIN = 7;
    WebView web;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setSupportZoom(false);
        web.setBackgroundColor(0xFF060A12);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (u.startsWith(BASE) || u.startsWith("https://telegram.org/")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception ignored) { }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "SRApp");
        setContentView(web);
        if (b != null) web.restoreState(b); else web.loadUrl(BASE + "/at?app=1");
    }

    @Override
    protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); web.saveState(o); }

    class Bridge {
        @JavascriptInterface
        public void qxLogin() {
            runOnUiThread(() -> startActivityForResult(new Intent(MainActivity.this, QxLoginActivity.class), RQ_LOGIN));
        }

        @JavascriptInterface
        public String version() { return "1.0"; }
    }

    @Override
    protected void onActivityResult(int rq, int res, Intent data) {
        super.onActivityResult(rq, res, data);
        if (rq == RQ_LOGIN && res == RESULT_OK && data != null) {
            String t = data.getStringExtra("t");
            if (t != null && t.length() >= 20)
                web.evaluateJavascript("window.onQxToken&&window.onQxToken(" + JSONObject.quote(t) + ")", null);
        }
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
