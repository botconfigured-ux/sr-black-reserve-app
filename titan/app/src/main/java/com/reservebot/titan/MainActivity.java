package com.reservebot.titan;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    static final String BASE = "https://ea-bot-production-9ad42ab7.up.railway.app";
    WebView web;
    int nid = 100;
    boolean failed = false;
    static final String OFFLINE = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'><style>body{margin:0;height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;background:#06070c;color:#eef1f8;font-family:sans-serif;text-align:center;padding:24px;box-sizing:border-box}b{font-size:20px;letter-spacing:3px;color:#ffdd7a}p{color:#8b93a9;font-size:14px;margin:12px 0 26px}button{border:0;border-radius:16px;padding:15px 34px;font-weight:800;letter-spacing:1px;background:linear-gradient(135deg,#ffdd7a,#f5b628,#e08a00);color:#1a1204}</style></head><body><div style='font-size:54px'>📡</div><b>TITAN × RESERVE</b><p>No connection to the server.<br>Check your internet and try again.</p><button onclick='SRApp.retry()'>TRY AGAIN</button></body></html>";

    SharedPreferences sp() { return getApplicationContext().getSharedPreferences("tt", Context.MODE_PRIVATE); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 3);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setSupportZoom(false);
        s.setUserAgentString(s.getUserAgentString() + " TitanReserveApp/1.0");
        web.setBackgroundColor(0xFF06070C);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        CookieManager.getInstance().setAcceptCookie(true);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (BASE.contains(String.valueOf(u.getHost()))) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) { failed = true; v.loadDataWithBaseURL(BASE, OFFLINE, "text/html", "utf-8", null); }
            }

            @Override
            public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
                try { ((android.view.ViewGroup) v.getParent()).removeView(v); v.destroy(); } catch (Throwable ignored) { }
                recreate();
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "SRApp");
        setContentView(web);
        web.loadUrl(BASE + "/titan?app=1");
    }

    @Override
    protected void onPause() { super.onPause(); try { CookieManager.getInstance().flush(); } catch (Throwable ignored) { } }

    @Override
    public void onBackPressed() { if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed(); }

    class Bridge {
        @JavascriptInterface public String tk() { return sp().getString("tk", ""); }
        @JavascriptInterface public void saveTk(String t) { try { if (t != null && t.length() >= 16) sp().edit().putString("tk", t).commit(); } catch (Throwable ignored) { } }
        @JavascriptInterface public void clearTk() { try { sp().edit().remove("tk").commit(); } catch (Throwable ignored) { } }
        @JavascriptInterface public void retry() { runOnUiThread(() -> { failed = false; web.loadUrl(BASE + "/titan?app=1"); }); }
        @JavascriptInterface public void copy(String t) {
            runOnUiThread(() -> { try { ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("TITAN", t)); } catch (Throwable ignored) { } });
        }
        @JavascriptInterface public void share(String t) {
            runOnUiThread(() -> { try { Intent i = new Intent(Intent.ACTION_SEND); i.setType("text/plain"); i.putExtra(Intent.EXTRA_TEXT, t); startActivity(Intent.createChooser(i, "Share")); } catch (Throwable ignored) { } });
        }
        @JavascriptInterface public void vibrate(int ms) {
            try { Vibrator vb = (Vibrator) getSystemService(VIBRATOR_SERVICE); if (vb == null) return;
                if (Build.VERSION.SDK_INT >= 26) vb.vibrate(VibrationEffect.createOneShot(Math.max(5, Math.min(ms, 400)), VibrationEffect.DEFAULT_AMPLITUDE)); else vb.vibrate(ms);
            } catch (Throwable ignored) { }
        }
        @JavascriptInterface public void notify(String title, String msg) {
            try {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel("res", "Live results", NotificationManager.IMPORTANCE_DEFAULT));
                PendingIntent pi = PendingIntent.getActivity(MainActivity.this, 0, new Intent(MainActivity.this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(MainActivity.this, "res") : new Notification.Builder(MainActivity.this);
                nb.setSmallIcon(android.R.drawable.stat_notify_more).setContentTitle(title).setContentText(msg).setAutoCancel(true).setContentIntent(pi);
                nm.notify(nid++, nb.build());
            } catch (Throwable ignored) { }
        }
    }
}
