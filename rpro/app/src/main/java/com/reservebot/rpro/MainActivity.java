package com.reservebot.rpro;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.webkit.WebResourceError;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.content.pm.PackageManager;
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
    boolean relogin = false, failed = false;
    int nid = 100;
    boolean loaded = false;
    String pendingQx = null;
    long qxAt = 0;
    static final String OFFLINE = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'><style>body{margin:0;height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;background:#06080e;color:#eef1f8;font-family:sans-serif;text-align:center;padding:24px;box-sizing:border-box}b{font-size:20px;letter-spacing:2px;color:#f6dc7a}p{color:#8a93a8;font-size:14px;margin:12px 0 26px}button{border:0;border-radius:16px;padding:15px 34px;font-weight:800;letter-spacing:1px;background:linear-gradient(135deg,#b8901f,#d4af37,#f6dc7a);color:#1b1405}</style></head><body><div style='font-size:54px'>📡</div><b>RESERVE PRO</b><p>No connection to the server.<br>Check your internet and try again.</p><button onclick='Android.retry()'>TRY AGAIN</button></body></html>";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((th, ex) -> {
            try { java.io.StringWriter sw = new java.io.StringWriter(); ex.printStackTrace(new java.io.PrintWriter(sw));
                  Store.sp(this).edit().putString("crash", sw.toString()).commit(); } catch (Throwable ignored) { }
            if (old != null) old.uncaughtException(th, ex);
        });
        relogin = getIntent() != null && getIntent().getIntExtra("relogin", 0) == 1;
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 3);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setSupportZoom(false);
        web.setBackgroundColor(0xFF06080E);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUserAgentString(s.getUserAgentString() + " ReserveProApp/1.0");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String url) {
                loaded = true;
                v.evaluateJavascript("window.onerror=function(m,s,l,c){try{new Image().src='/rpro?jserr='+encodeURIComponent(String(m)+' @'+l+':'+c)}catch(e){}};window.addEventListener('unhandledrejection',function(e){try{new Image().src='/rpro?jsrej='+encodeURIComponent(String(e.reason&&e.reason.message||e.reason))}catch(x){}});", null);
                if (pendingQx != null) { final String t = pendingQx; pendingQx = null; v.postDelayed(() -> v.evaluateJavascript("window.onQxToken&&window.onQxToken(" + JSONObject.quote(t) + ")", null), 2500); }
                v.evaluateJavascript("(function(){try{return localStorage.getItem('srtk')||''}catch(e){return ''}})()", r -> {
                    String t = r == null ? "" : r.replace("\"", "");
                    if (t.length() >= 16) { try { Store.setTk(MainActivity.this, t); RefreshJob.schedule(MainActivity.this); } catch (Throwable e) { rep("pf", e); } }
                    if (relogin && t.length() >= 16) { relogin = false; startActivityForResult(new Intent(MainActivity.this, QxLoginActivity.class), RQ_LOGIN); }
                });
            }

            @Override
            public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
                Store.sp(MainActivity.this).edit().putString("crash", "renderer gone crash=" + (d != null && d.didCrash())).commit();
                try { ((android.view.ViewGroup) v.getParent()).removeView(v); v.destroy(); } catch (Throwable ignored) { }
                recreate();
                return true;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) { failed = true; v.loadDataWithBaseURL(null, OFFLINE, "text/html", "utf-8", null); }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (u.startsWith(BASE) || u.startsWith("https://telegram.org/")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception ignored) { }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "SRApp");
        web.addJavascriptInterface(new Bridge(), "Android");
        setContentView(web);
        if (Store.sp(this).getBoolean("alive", false) && Store.sp(this).getString("crash", "").isEmpty()) Store.sp(this).edit().putString("crash", "died without java crash (killed/native)").commit();
        Store.sp(this).edit().putBoolean("alive", true).commit();
        String cr = Store.sp(this).getString("crash", "");
        String q = "";
        if (!cr.isEmpty()) { Store.sp(this).edit().remove("crash").commit(); try { q = "&crash=" + java.net.URLEncoder.encode(cr.length() > 1500 ? cr.substring(0, 1500) : cr, "UTF-8"); } catch (Exception ignored) { } }
        web.loadUrl(BASE + "/rpro?app=1" + q);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i != null && i.getIntExtra("relogin", 0) == 1) startActivityForResult(new Intent(this, QxLoginActivity.class), RQ_LOGIN);
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        try { if (!Store.tk(this).isEmpty()) { RefreshJob.schedule(this); if (System.currentTimeMillis() - qxAt > 120000) RefreshJob.now(this); } } catch (Throwable e) { rep("resume", e); }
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

        @JavascriptInterface
        public void copy(String t) {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("RESERVE PRO", t));
        }

        @JavascriptInterface
        public void share(String t) {
            Intent i = new Intent(Intent.ACTION_SEND); i.setType("text/plain"); i.putExtra(Intent.EXTRA_TEXT, t);
            startActivity(Intent.createChooser(i, "Share"));
        }

        @JavascriptInterface
        public void vibrate(int ms) {
            try { Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE); v.vibrate(VibrationEffect.createOneShot(Math.max(5, Math.min(ms, 400)), VibrationEffect.DEFAULT_AMPLITUDE)); } catch (Exception e) { }
        }

        @JavascriptInterface
        public void retry() { runOnUiThread(() -> { failed = false; web.loadUrl(BASE + "/rpro?app=1"); }); }

        @JavascriptInterface
        public void notify(String title, String msg) {
            try {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel("sig", "Signal alerts", NotificationManager.IMPORTANCE_HIGH));
                Intent i = new Intent(MainActivity.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
                PendingIntent pi = PendingIntent.getActivity(MainActivity.this, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(MainActivity.this, "sig") : new Notification.Builder(MainActivity.this);
                nb.setSmallIcon(R.mipmap.ic_launcher).setContentTitle(title).setContentText(msg).setAutoCancel(true).setContentIntent(pi);
                nm.notify(nid++ % 20 + 100, nb.build());
            } catch (Exception e) { }
        }

        @JavascriptInterface
        public String tk() { try { return Store.tk(MainActivity.this); } catch (Throwable e) { return ""; } }

        @JavascriptInterface
        public void clearTk() { try { Store.sp(MainActivity.this).edit().remove("tk").commit(); } catch (Throwable e) { } }

        @JavascriptInterface
        public void saveTk(String t) { try { Store.setTk(MainActivity.this, t); } catch (Throwable e) { rep("saveTk", e); } try { RefreshJob.schedule(MainActivity.this); } catch (Throwable e) { rep("schedule", e); } }
    }

    @Override
    protected void onActivityResult(int rq, int res, Intent data) {
        super.onActivityResult(rq, res, data);
        if (rq == RQ_LOGIN && res == RESULT_OK && data != null) {
            String t = data.getStringExtra("t");
            qxAt = System.currentTimeMillis();
            if (t != null && t.length() >= 20) {
                if (loaded && web != null) web.evaluateJavascript("window.onQxToken&&window.onQxToken(" + JSONObject.quote(t) + ")", null);
                else pendingQx = t;
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (failed) { super.onBackPressed(); return; }
        web.evaluateJavascript("(window.appBack&&window.appBack())?1:0", v -> { if (!"1".equals(v)) { if (web.canGoBack()) web.goBack(); else finish(); } });
    }

    @Override protected void onStop() { try { Store.sp(this).edit().putBoolean("alive", false).commit(); } catch (Throwable ignored) { } super.onStop(); }
    @Override protected void onStart() { super.onStart(); try { Store.sp(this).edit().putBoolean("alive", true).commit(); } catch (Throwable ignored) { } }

    void rep(String w, Throwable e) { try { java.io.StringWriter sw = new java.io.StringWriter(); e.printStackTrace(new java.io.PrintWriter(sw)); Store.sp(this).edit().putString("crash", w + ": " + sw).commit(); } catch (Throwable ignored) { } }

    @Override protected void onPause() { web.onPause(); try { android.webkit.CookieManager.getInstance().flush(); } catch (Exception e) { } super.onPause(); }
}
