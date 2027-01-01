package com.reservebot.futures;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

public class MainActivity extends Activity {
    static final String URL = "https://fs-bot-production.up.railway.app/";
    WebView web;
    boolean failed = false;

    static final String OFFLINE = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'><style>body{margin:0;height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;background:#06080e;color:#eef1f8;font-family:sans-serif;text-align:center;padding:24px;box-sizing:border-box}"
        + "b{font-size:20px;letter-spacing:2px;color:#f6dc7a}p{color:#8a93a8;font-size:14px;margin:12px 0 26px}button{border:0;border-radius:16px;padding:15px 34px;font-weight:800;letter-spacing:1px;background:linear-gradient(135deg,#b8901f,#d4af37,#f6dc7a);color:#1b1405}</style></head>"
        + "<body><div style='font-size:54px'>📡</div><b>RESERVE FUTURES</b><p>No connection to the signal server.<br>Check your internet and try again.</p><button onclick='Android.retry()'>TRY AGAIN</button></body></html>";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#06080e"));
        w.setNavigationBarColor(Color.parseColor("#06080e"));
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#06080e"));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setUserAgentString(s.getUserAgentString() + " ReserveFuturesApp/1.0");
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String h = u.getHost() == null ? "" : u.getHost();
                if (h.endsWith("fs-bot-production.up.railway.app")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception e) { toast("Can't open link"); }
                return true;
            }
            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) { failed = true; v.loadDataWithBaseURL(null, OFFLINE, "text/html", "utf-8", null); }
            }
        });
        setContentView(web);
        if (b != null) web.restoreState(b); else web.loadUrl(URL);
    }

    void toast(String t) { runOnUiThread(() -> Toast.makeText(this, t, Toast.LENGTH_SHORT).show()); }

    class Bridge {
        @JavascriptInterface public void copy(String t) {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("RESERVE FUTURES", t));
        }
        @JavascriptInterface public void share(String t) {
            Intent i = new Intent(Intent.ACTION_SEND); i.setType("text/plain"); i.putExtra(Intent.EXTRA_TEXT, t);
            startActivity(Intent.createChooser(i, "Share signals"));
        }
        @JavascriptInterface public void vibrate(int ms) {
            try { Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE); v.vibrate(VibrationEffect.createOneShot(Math.max(5, Math.min(ms, 200)), VibrationEffect.DEFAULT_AMPLITUDE)); } catch (Exception e) { }
        }
        @JavascriptInterface public void retry() { runOnUiThread(() -> { failed = false; web.loadUrl(URL); }); }
    }

    @Override
    public void onBackPressed() {
        if (failed) { super.onBackPressed(); return; }
        web.evaluateJavascript("(window.appBack&&window.appBack())?1:0", v -> { if (!"1".equals(v)) { if (web.canGoBack()) web.goBack(); else finish(); } });
    }

    @Override protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); web.saveState(o); }
    @Override protected void onResume() { super.onResume(); web.onResume(); }
    @Override protected void onPause() { web.onPause(); super.onPause(); }
}
