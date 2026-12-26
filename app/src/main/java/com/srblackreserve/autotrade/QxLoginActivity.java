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
    static final String LOGIN = "https://quotex.com/en/sign-in";
    static final int GOLD = 0xFFD9AD55, BG = 0xFF060A12, CARD = 0xFF101A2A;
    WebView web;
    FrameLayout root;
    LinearLayout form;
    EditText em, pw;
    TextView st;
    boolean done = false, filled = false;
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
        s.setUserAgentString(s.getUserAgentString().replace("; wv", ""));
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        web.addJavascriptInterface(new Js(), "SRQX");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String url) {
                if (url == null) return;
                if (url.contains("/trade") || url.contains("/demo-trade")) { grab(); return; }
                if (url.contains("sign-in") && !filled && mail.length() > 0) fill();
            }
        });
        web.setVisibility(View.GONE);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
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

        st = text("Your login happens on your own phone and internet. Your password is sent only to Quotex — never to our server.", 11.5f, 0xFF66758C, false, dp(16));
        form.addView(st);
        return form;
    }

    void start() {
        mail = em.getText().toString().trim();
        pass = pw.getText().toString();
        if (!mail.contains("@") || pass.length() < 4) { Toast.makeText(this, "Enter your Quotex email and password", Toast.LENGTH_SHORT).show(); return; }
        filled = false;
        form.setVisibility(View.GONE);
        web.setVisibility(View.VISIBLE);
        Toast.makeText(this, "Logging in to Quotex… if it asks for a code, enter it on the page.", Toast.LENGTH_LONG).show();
        web.loadUrl(LOGIN);
    }

    void fill() {
        filled = true;
        String js = "(function(m,p,n){function go(){var e=document.querySelector('input[name=email],input[type=email]'),"
                + "w=document.querySelector('input[name=password],input[type=password]');"
                + "if(!e||!w){if(n-->0)return setTimeout(go,700);return}"
                + "var set=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;"
                + "[[e,m],[w,p]].forEach(function(x){x[0].focus();set.call(x[0],x[1]);x[0].dispatchEvent(new Event('input',{bubbles:true}));x[0].dispatchEvent(new Event('change',{bubbles:true}))});"
                + "setTimeout(function(){var f=w.form,b=f&&f.querySelector('button[type=submit],button:not([type=button])');if(b)b.click();else if(f)f.requestSubmit?f.requestSubmit():f.submit()},400)}go()})("
                + JSONObject.quote(mail) + "," + JSONObject.quote(pass) + ",15)";
        web.evaluateJavascript(js, null);
    }

    void grab() {
        if (done) return;
        web.evaluateJavascript("(function(){var t='';try{t=(window.settings&&window.settings.token)||''}catch(e){}"
                + "if(t){SRQX.token(t);return}"
                + "fetch('/api/v1/cabinets/digest',{credentials:'include'}).then(function(r){return r.json()})"
                + ".then(function(d){SRQX.token((d&&d.data&&d.data.token)||'')}).catch(function(){SRQX.token('')})})()", null);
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
        if (web.getVisibility() == View.VISIBLE && !done) { web.setVisibility(View.GONE); form.setVisibility(View.VISIBLE); return; }
        super.onBackPressed();
    }
}
