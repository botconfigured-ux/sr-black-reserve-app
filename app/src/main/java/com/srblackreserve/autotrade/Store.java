package com.srblackreserve.autotrade;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Saved on this phone only. The Quotex email + password are encrypted with a key that lives in the
 * Android Keystore (hardware-backed where available) — they can't be read by other apps and are
 * never sent to the bot server. The bot only receives the session key after a login.
 */
final class Store {
    private static final String ALIAS = "sr_qx_cred";
    private Store() { }

    static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("sr", Context.MODE_PRIVATE); }

    static String tk(Context c) { return sp(c).getString("tk", ""); }
    static void setTk(Context c, String t) { if (t != null && t.length() >= 16) sp(c).edit().putString("tk", t).apply(); }

    static String host(Context c) { return sp(c).getString("host", "quotex.com"); }
    static void setHost(Context c, String h) { if (h != null && h.contains(".")) sp(c).edit().putString("host", h).apply(); }

    static boolean auto(Context c) { return sp(c).getBoolean("auto", true); }
    static void setAuto(Context c, boolean on) { sp(c).edit().putBoolean("auto", on).apply(); }

    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if (ks.containsAlias(ALIAS)) return ((KeyStore.SecretKeyEntry) ks.getEntry(ALIAS, null)).getSecretKey();
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }

    static void saveCred(Context c, String mail, String pass) {
        try {
            Cipher ci = Cipher.getInstance("AES/GCM/NoPadding"); ci.init(Cipher.ENCRYPT_MODE, key());
            byte[] ct = ci.doFinal((mail + "\n" + pass).getBytes(StandardCharsets.UTF_8));
            sp(c).edit().putString("cv", Base64.encodeToString(ci.getIV(), Base64.NO_WRAP))
                    .putString("cd", Base64.encodeToString(ct, Base64.NO_WRAP)).apply();
        } catch (Exception ignored) { }
    }

    /** → {mail, pass} or null */
    static String[] cred(Context c) {
        try {
            String iv = sp(c).getString("cv", ""), cd = sp(c).getString("cd", "");
            if (iv.isEmpty() || cd.isEmpty()) return null;
            Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
            ci.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)));
            String s = new String(ci.doFinal(Base64.decode(cd, Base64.NO_WRAP)), StandardCharsets.UTF_8);
            int i = s.indexOf('\n');
            return i > 0 ? new String[]{s.substring(0, i), s.substring(i + 1)} : null;
        } catch (Exception e) { return null; }
    }

    static void clearCred(Context c) { sp(c).edit().remove("cv").remove("cd").apply(); }
}
