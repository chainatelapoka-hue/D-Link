package com.example.dlink;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.CookieHandler;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Talks to a D-Link DIR-615 admin page on the user's own router.
 * Login: POST login.cgi with username and MD5(password), as the router's
 * own login page does. Status is then read from status.htm.
 */
public class RouterClient {

    private final String baseUrl;
    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);

    public RouterClient(String host) {
        this.baseUrl = "http://" + host.trim();
    }

    public static String md5Hex(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Returns true if the router accepted the login. */
    public boolean login(String user, String password) throws Exception {
        String body = "username=" + enc(user)
                + "&password=" + enc(md5Hex(password))
                + "&submit.htm%3Flogin.htm=0";
        HttpURLConnection c = open("/login.cgi");
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        try (OutputStream os = c.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }
        int code = c.getResponseCode();
        String resp = read(c);
        // A failed login returns the login page again.
        return code == 200 && !resp.contains("name=\"password\"");
    }

    /** Fetches status.htm after a successful login. */
    public String fetchStatus() throws Exception {
        HttpURLConnection c = open("/status.htm");
        c.setRequestMethod("GET");
        return read(c);
    }

    private HttpURLConnection open(String path) throws Exception {
        // Share cookies across requests so the router session persists.
        CookieHandler.setDefault(cookies);
        HttpURLConnection c = (HttpURLConnection) new URL(baseUrl + path).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setInstanceFollowRedirects(false);
        return c;
    }

    private static String read(HttpURLConnection c) throws Exception {
        InputStream in = c.getResponseCode() >= 400 ? c.getErrorStream() : c.getInputStream();
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toString(StandardCharsets.UTF_8.name());
    }

    private static String enc(String s) throws Exception {
        return URLEncoder.encode(s, StandardCharsets.UTF_8.name());
    }
}
