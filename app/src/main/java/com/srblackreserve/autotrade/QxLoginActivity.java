package com.srblackreserve.autotrade;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;

/**
 * Email + password login, done on the user's own phone and own internet.
 * The app fills Quotex's real sign-in page (shown on screen) and submits it,
 * so Quotex sees a normal visitor. The password never leaves the phone except to Quotex.
 * If Quotex asks for an email code or a check, the user completes it on the page.
 * After login the session key is handed to the bot, which then auto-trades.
 */
public class QxLoginActivity extends Activity {
    static final String LOGIN = QxJs.SIGN_IN;
    static final int GOLD = 0xFFD9AD55, BG = 0xFF060A12, CARD = 0xFF101A2A;
    WebView web;
    FrameLayout root;
    LinearLayout form;
    EditText em, pw;
    CheckBox keep;
    TextView st;
    boolean done = false, filled = false, loaded = false;
    LinearLayout pane;
    TextView url;
    android.widget.ProgressBar bar;
    int hi = 0, gen = 0;
    final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    String mail = "", pass = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setUserAgentString(s.getUserAgentString().replace("; wv", "").replace("Version/4.0 ", ""));
        try {                                                       // don't announce the app's package in every request (some sites then show a blank page)
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST))
                androidx.webkit.WebSettingsCompat.setRequestedWithHeaderOriginAllowList(s, java.util.Collections.emptySet());
        } catch (Throwable ignored) { }
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        web.setBackgroundColor(Color.WHITE);
        web.addJavascriptInterface(new Js(), "SRQX");
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) { bar.setProgress(p); bar.setVisibility(p < 100 ? View.VISIBLE : View.GONE); }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView v, String url, android.graphics.Bitmap f) { loaded = false; status("⏳ " + host(url)); }

            @Override
            public void onPageFinished(WebView v, String url) {
                if (url == null) return;
                loaded = true; status("🌐 " + host(url) + (url.contains("sign-in") ? " · sign in" : ""));
                if (url.contains("/trade") || url.contains("/demo-trade")) { grab(); return; }
                if (url.contains("sign-in") && !filled && mail.length() > 0) fill();
            }

            @Override
            public void onReceivedError(WebView v, android.webkit.WebResourceRequest rq, android.webkit.WebResourceError er) {
                if (rq != null && rq.isForMainFrame()) { status("⚠️ " + er.getDescription()); next("can't open " + host(rq.getUrl().toString())); }
            }

            @Override
            public void onReceivedHttpError(WebView v, android.webkit.WebResourceRequest rq, android.webkit.WebResourceResponse r) {
                if (rq != null && rq.isForMainFrame() && r.getStatusCode() >= 500) status("⚠️ HTTP " + r.getStatusCode() + " — tap ↻ or 🌐");
            }
        });

        pane = new LinearLayout(this);
        pane.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(10), dp(6), dp(6), dp(6));
        top.setBackgroundColor(CARD);
        url = new TextView(this);
        url.setTextColor(0xFFB8C2D3);
        url.setTextSize(12);
        url.setSingleLine(true);
        top.addView(url, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(small("↻", v -> { filled = false; web.reload(); }));
        top.addView(small("🌐", v -> next("switching site")));
        top.addView(small("✕", v -> onBackPressed()));
        pane.addView(top, new LinearLayout.LayoutParams(-1, -2));
        bar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        pane.addView(bar, new LinearLayout.LayoutParams(-1, dp(3)));
        pane.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        pane.setVisibility(View.GONE);
        root.addView(pane, new FrameLayout.LayoutParams(-1, -1));
        root.addView(buildForm(), new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    View buildForm() {
        form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setGravity(Gravity.CENTER_VERTICAL);
        int p = dp(22);
        form.setPadding(p, p, p, p);
        form.setBackgroundColor(BG);

        TextView logo = new TextView(this);
        logo.setText("SR");
        logo.setTextColor(0xFF1A1204);
        logo.setTypeface(Typeface.DEFAULT_BOLD);
        logo.setTextSize(22);
        logo.setGravity(Gravity.CENTER);
        GradientDrawable lg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFF2CF7E, 0xFFA87B2A});
        lg.setCornerRadius(dp(16));
        logo.setBackground(lg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), dp(64));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        form.addView(logo, lp);

        form.addView(text("BLACK RESERVE", 18, GOLD, true, dp(14)));
        form.addView(text("Log in with your Quotex account", 13, 0xFF8592A8, false, dp(4)));

        em = input("Quotex email", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        pw = input("Password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(em, field(dp(26)));
        form.addView(pw, field(dp(10)));
        keep = new CheckBox(this);
        keep.setText("Remember on this phone & re-login automatically");
        keep.setTextColor(0xFFB8C2D3);
        keep.setTextSize(12.5f);
        keep.setChecked(true);
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        kp.topMargin = dp(10);
        form.addView(keep, kp);
        String[] sc = Store.cred(this);
        if (sc != null) { em.setText(sc[0]); pw.setText(sc[1]); }

        Button go = new Button(this);
        go.setText("🔐  LOG IN");
        go.setAllCaps(false);
        go.setTextColor(0xFF1A1204);
        go.setTypeface(Typeface.DEFAULT_BOLD);
        go.setTextSize(16);
        GradientDrawable gb = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFF2CF7E, 0xFFB98A35});
        gb.setCornerRadius(dp(14));
        go.setBackground(gb);
        go.setOnClickListener(v -> start());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(54));
        bp.topMargin = dp(18);
        form.addView(go, bp);

        st = text("Your login happens on your own phone and internet. Your password is saved encrypted on this phone only and sent only to Quotex — never to our server.", 11.5f, 0xFF66758C, false, dp(16));
        form.addView(st);
        return form;
    }

    void start() {
        mail = em.getText().toString().trim();
        pass = pw.getText().toString();
        if (!mail.contains("@") || pass.length() < 4) { Toast.makeText(this, "Enter your Quotex email and password", Toast.LENGTH_SHORT).show(); return; }
        filled = false;
        form.setVisibility(View.GONE);
        pane.setVisibility(View.VISIBLE);
        Toast.makeText(this, "Opening Quotex… if it asks for a code, enter it on the page.", Toast.LENGTH_LONG).show();
        hi = Math.max(0, java.util.Arrays.asList(QxJs.HOSTS).indexOf(Store.host(this)));
        open();
    }

    void open() {
        filled = false; loaded = false; final int my = ++gen;
        String h = QxJs.HOSTS[hi % QxJs.HOSTS.length];
        status("⏳ " + h);
        web.loadUrl("https://" + h + "/en/sign-in");
        ui.postDelayed(() -> { if (my == gen && !loaded && !done) next(h + " is not answering"); }, 25000);
    }

    void next(String why) {
        if (done) return;
        hi++;
        if (hi >= QxJs.HOSTS.length * 2) { status("⚠️ Quotex didn't open — check your internet, then tap ↻"); return; }
        Toast.makeText(this, "⚠️ " + why + " — trying " + QxJs.HOSTS[hi % QxJs.HOSTS.length], Toast.LENGTH_SHORT).show();
        open();
    }

    void status(String t) { if (url != null) url.setText(t); }

    static String host(String u) { try { return android.net.Uri.parse(u).getHost(); } catch (Exception e) { return u; } }

    TextView small(String t, View.OnClickListener l) {
        TextView b = new TextView(this);
        b.setText(t);
        b.setTextSize(17);
        b.setTextColor(GOLD);
        b.setGravity(Gravity.CENTER);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(36)));
        return b;
    }

    void fill() {
        filled = true;
        web.evaluateJavascript(QxJs.fill(mail, pass), null);
    }

    void grab() {
        if (done) return;
        web.evaluateJavascript(QxJs.grab("SRQX"), null);
    }

    class Js {
        @JavascriptInterface
        public void token(String t) {
            runOnUiThread(() -> {
                if (done) return;
                if (t == null || t.length() < 20) {
                    Toast.makeText(QxLoginActivity.this, "Logged in? Open the trading page once, then come back.", Toast.LENGTH_LONG).show();
                    return;
                }
                done = true;
                try { Store.setHost(QxLoginActivity.this, host(web.getUrl())); } catch (Exception ignored) { }
                if (keep != null && keep.isChecked()) { Store.saveCred(QxLoginActivity.this, mail, pass); Store.setAuto(QxLoginActivity.this, true); }
                pass = "";
                Intent i = new Intent();
                i.putExtra("t", t);
                setResult(RESULT_OK, i);
                finish();
            });
        }
    }

    TextView text(String s, float sz, int col, boolean bold, int top) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sz);
        t.setTextColor(col);
        t.setGravity(Gravity.CENTER);
        if (bold) { t.setTypeface(Typeface.DEFAULT_BOLD); t.setLetterSpacing(0.08f); }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = top;
        t.setLayoutParams(p);
        return t;
    }

    EditText input(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(type);
        e.setSingleLine(true);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(0xFF5A6880);
        e.setTextSize(15);
        e.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), 0xFF1F2D45);
        e.setBackground(g);
        return e;
    }

    LinearLayout.LayoutParams field(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(52));
        p.topMargin = top;
        return p;
    }

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override
    public void onBackPressed() {
        if (pane.getVisibility() == View.VISIBLE && !done) { gen++; web.stopLoading(); pane.setVisibility(View.GONE); form.setVisibility(View.VISIBLE); return; }
        super.onBackPressed();
    }
}
