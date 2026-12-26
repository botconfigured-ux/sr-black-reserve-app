package com.srblackreserve.autotrade;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONObject;

/**
 * Keeps auto-trading logged in. Every ~15 min (and when the app opens) it asks the bot whether the
 * Quotex session still works. If not, it opens Quotex's site invisibly on this phone, using this phone's
 * own Quotex cookies — and, if Quotex asks to sign in again, the email + password saved on this phone —
 * then sends the new session key to the bot. If Quotex wants an email code or a check, it stops and
 * shows a notification so the user finishes the login themselves.
 */
public class RefreshJob extends JobService {
    static final int ID = 7101, ID_NOW = 7102;
    final Handler ui = new Handler(Looper.getMainLooper());
    WebView web;
    JobParameters job;
    boolean done, filled;

    static void schedule(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        ComponentName cn = new ComponentName(c, RefreshJob.class);
        boolean has = false;
        for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == ID) has = true;
        if (!has) js.schedule(new JobInfo.Builder(ID, cn).setPeriodic(15 * 60 * 1000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
    }

    static void now(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js != null) js.schedule(new JobInfo.Builder(ID_NOW, new ComponentName(c, RefreshJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setOverrideDeadline(5000).build());
    }

    @Override
    public boolean onStartJob(JobParameters p) {
        job = p;
        final String tk = Store.tk(this);
        if (tk.isEmpty() || !Store.auto(this)) return false;
        new Thread(() -> {
            JSONObject b = new JSONObject();
            try { b.put("tk", tk); } catch (Exception ignored) { }
            JSONObject r = Net.post("/api/app/need", b);
            if (r == null || !r.optBoolean("need", false)) { jobFinished(p, false); return; }
            ui.post(this::login);
        }).start();
        return true;
    }

    void login() {
        web = new WebView(getApplicationContext());
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
        s.setUserAgentString(s.getUserAgentString().replace("; wv", "").replace("Version/4.0 ", ""));
        try {
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST))
                androidx.webkit.WebSettingsCompat.setRequestedWithHeaderOriginAllowList(s, java.util.Collections.emptySet());
        } catch (Throwable ignored) { }
        CookieManager.getInstance().setAcceptCookie(true);
        web.addJavascriptInterface(new Js(), "SRBG");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String url) {
                if (done || url == null) return;
                if (url.contains("/trade") || url.contains("/demo-trade")) { v.evaluateJavascript(QxJs.grab("SRBG"), null); return; }
                if (url.contains("sign-in")) {
                    String[] c = Store.cred(RefreshJob.this);
                    if (c == null) { ask(); return; }
                    if (!filled) { filled = true; v.evaluateJavascript(QxJs.fill(c[0], c[1]), null); }
                }
            }
        });
        web.loadUrl("https://" + Store.host(this) + "/en/trade");
        ui.postDelayed(() -> { if (!done) ask(); }, 75000);          // code / captcha / slow network → the user finishes it
    }

    class Js {
        @JavascriptInterface
        public void token(String t) {
            if (done) return;
            if (t == null || t.length() < 20) return;
            done = true;
            final String tk = Store.tk(RefreshJob.this);
            new Thread(() -> {
                JSONObject b = new JSONObject();
                try { b.put("tk", tk); b.put("ssid", t); b.put("bg", 1); } catch (Exception ignored) { }
                JSONObject r = Net.post("/api/app/qxtok", b);
                if (r == null || r.has("err")) ui.post(RefreshJob.this::ask);
                CookieManager.getInstance().flush();
                ui.post(RefreshJob.this::finish);
            }).start();
        }
    }

    void ask() {
        done = true;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) {
            if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel("login", "Quotex login", NotificationManager.IMPORTANCE_HIGH));
            Intent i = new Intent(this, MainActivity.class).putExtra("relogin", 1).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(this, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "login") : new Notification.Builder(this);
            nm.notify(1, nb.setSmallIcon(android.R.drawable.stat_notify_error).setContentTitle("Quotex login needed")
                    .setContentText("Tap to log in again — auto-trading is paused until then.").setContentIntent(pi).setAutoCancel(true).build());
        }
        finish();
    }

    void finish() {
        if (web != null) { try { web.destroy(); } catch (Exception ignored) { } web = null; }
        if (job != null) { jobFinished(job, false); job = null; }
    }

    @Override
    public boolean onStopJob(JobParameters p) { ui.post(this::finish); return true; }
}
