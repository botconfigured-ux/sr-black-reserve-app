package com.srblackreserve.autotrade;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Tiny JSON POST to the bot server (call off the main thread). */
final class Net {
    private Net() { }

    static JSONObject post(String path, JSONObject body) {
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(BuildConfigBase.URL + path).openConnection();
            h.setConnectTimeout(15000); h.setReadTimeout(70000); h.setRequestMethod("POST"); h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = h.getOutputStream()) { o.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
            InputStream in = h.getResponseCode() < 400 ? h.getInputStream() : h.getErrorStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] buf = new byte[4096]; int n;
            while (in != null && (n = in.read(buf)) > 0) b.write(buf, 0, n);
            return new JSONObject(b.toString("UTF-8"));
        } catch (Exception e) {
            return null;
        } finally { if (h != null) h.disconnect(); }
    }
}
