package com.srblackreserve.autotrade;

import org.json.JSONObject;

/** The two page scripts used on Quotex's own site (on the phone): read the session key, fill the sign-in form. */
final class QxJs {
    private QxJs() { }
    static final String[] HOSTS = {"quotex.com", "qxbroker.com", "quotex.io"};   // official site + mirrors (some networks block one of them)
    static final String SIGN_IN = "https://quotex.com/en/sign-in";
    static final String TRADE = "https://quotex.com/en/trade";

    static String grab(String iface) {
        return "(function(){var t='';try{t=(window.settings&&window.settings.token)||''}catch(e){}"
                + "if(t){" + iface + ".token(t);return}"
                + "fetch('/api/v1/cabinets/digest',{credentials:'include'}).then(function(r){return r.json()})"
                + ".then(function(d){" + iface + ".token((d&&d.data&&d.data.token)||'')}).catch(function(){" + iface + ".token('')})})()";
    }

    /** fills email + password like a person would (no hidden tricks); if Quotex shows a code/captcha step, nothing is bypassed. */
    static String fill(String mail, String pass) {
        return "(function(m,p,n){function go(){var e=document.querySelector('input[name=email],input[type=email]'),"
                + "w=document.querySelector('input[name=password],input[type=password]');"
                + "if(!e||!w){if(n-->0)return setTimeout(go,700);return}"
                + "var set=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;"
                + "[[e,m],[w,p]].forEach(function(x){x[0].focus();set.call(x[0],x[1]);x[0].dispatchEvent(new Event('input',{bubbles:true}));x[0].dispatchEvent(new Event('change',{bubbles:true}))});"
                + "setTimeout(function(){var f=w.form,b=f&&f.querySelector('button[type=submit],button:not([type=button])');if(b)b.click();else if(f)f.requestSubmit?f.requestSubmit():f.submit()},400)}go()})("
                + JSONObject.quote(mail) + "," + JSONObject.quote(pass) + ",15)";
    }
}
