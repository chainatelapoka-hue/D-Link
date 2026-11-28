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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Talks to the D-Link DIR-615 admin pages on the user's own router.
 * Login posts MD5(password) to login.cgi, the same as the router's own page.
 */
public class RouterClient {

    private final String baseUrl;
    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);

    public RouterClient(String host) {
        this.baseUrl = "http://" + host.trim();
        CookieHandler.setDefault(cookies);
    }

    /** Current Wi-Fi settings as read from wlan_basic.htm, plus the form token. */
    public static class Wlan {
        public String ssid = "";
        public String token = "";
        public String band = "10";
        public String chan = "0";
        public String chanwid = "1";
        public String domain = "1";
        public String method = "6";
        public String methodCur = "6";
        public String length = "1";
        public String format = "2";
        public String authType = "2";
        public boolean broadcast = true;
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
                + "&" + enc("submit.htm?login.htm") + "=0";
        HttpURLConnection c = open("/login.cgi");
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        try (OutputStream os = c.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }
        int code = c.getResponseCode();
        String resp = read(c);
        return code == 200 && !resp.contains("name=\"password\"");
    }

    public String fetchStatus() throws Exception {
        return get("/status.htm");
    }

    /** Reads the current Wi-Fi form values and its per-load token. */
    public Wlan fetchWlan() throws Exception {
        String html = get("/wlan_basic.htm");
        Wlan w = new Wlan();
        w.ssid = grab(html, "name=ssid[^>]*?value=\"([^\"]*)\"", w.ssid);
        w.token = grab(html, "submit\\.htm\\?wlan_basic\\.htm\"\\s+VALUE=\"(\\d+)\"", "");
        w.broadcast = Pattern.compile("name=\"hiddenSSID\"\\s+checked", Pattern.CASE_INSENSITIVE)
                .matcher(html).find();
        w.band = grab(html, "wlanBasicSetup\\.band\\.value = (\\d+);", w.band);
        w.chanwid = grab(html, "wlanBasicSetup\\.chanwid\\.value = (\\d+);", w.chanwid);
        w.method = grab(html, "wlanBasicSetup\\.method\\.value = (\\d+);", w.method);
        w.methodCur = grab(html, "name=\"method_cur\" value=\\s*\"(\\d+)\"", w.methodCur);
        w.length = grab(html, "wlanBasicSetup\\.length\\.value = (\\d+);", w.length);
        w.format = grab(html, "wlanBasicSetup\\.format\\.value = (\\d+);", w.format);
        w.authType = grab(html, "wlanBasicSetup\\.authType\\.value = (\\d+);", w.authType);
        if (w.token.isEmpty()) throw new IllegalStateException("Wi-Fi ফর্মের টোকেন পাওয়া যায়নি");
        return w;
    }

    /**
     * Posts the Wi-Fi form the same way the router's Apply button does.
     * An empty newPsk keeps the existing key (the page's placeholder value).
     */
    public void saveWlan(Wlan w, String newSsid, String newPsk) throws Exception {
        String psk = newPsk.isEmpty() ? "****************" : newPsk;
        int[] rates = basicOper(bandCode(w.band));
        StringBuilder b = new StringBuilder();
        add(b, "ssid", newSsid);
        if (w.broadcast) add(b, "hiddenSSID", "on");
        add(b, "band", w.band);
        add(b, "chan", w.chan);
        add(b, "chanwid", w.chanwid);
        add(b, "domain", w.domain);
        add(b, "method", w.method);
        add(b, "method_cur", w.methodCur);
        add(b, "pskFormat", "0");
        add(b, "pskValue", psk);
        add(b, "checkWPS2", "1");
        add(b, "length", w.length);
        add(b, "format", w.format);
        add(b, "authType", w.authType);
        add(b, "basicrates", String.valueOf(rates[0]));
        add(b, "operrates", String.valueOf(rates[1]));
        add(b, "save", "Apply");
        add(b, "submit.htm?wlan_basic.htm", w.token);

        HttpURLConnection c = open("/form2WlanBasicSetup.cgi");
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        try (OutputStream os = c.getOutputStream()) {
            os.write(b.toString().getBytes(StandardCharsets.UTF_8));
        }
        read(c);
    }

    /** Maps the <select> value to the band code used by the router's JavaScript. */
    static int bandCode(String v) {
        switch (v) {
            case "0": return 1;
            case "1": return 2;
            case "2": return 3;
            case "7": return 8;
            case "9": return 10;
            case "10": return 11;
            default: return 4;
        }
    }

    /** Same bit logic as saveChanges() in wlan_basic.htm (WiFiTest = 0). Returns {basic, oper}. */
    static int[] basicOper(int band) {
        int basic = 0, oper = 0;
        if ((band & 1) != 0) { basic |= 0xf; oper |= 0xf; }
        if ((band & 2) != 0 || (band & 4) != 0) {
            oper |= 0xff0;
            if ((band & 1) == 0) basic = 0x1f0;
        }
        if ((band & 8) != 0) {
            if ((band & 3) == 0) oper |= 0xfff;
            if ((band & 1) != 0) basic = 0xf;
            else if ((band & 2) != 0) basic = 0x1f0;
            else basic = 0xf;
        }
        oper |= basic;
        return new int[]{basic, oper};
    }

    private String get(String path) throws Exception {
        HttpURLConnection c = open(path);
        c.setRequestMethod("GET");
        return read(c);
    }

    private HttpURLConnection open(String path) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(baseUrl + path).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setInstanceFollowRedirects(false);
        return c;
    }

    private static String grab(String html, String regex, String fallback) {
        Matcher m = Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(html);
        return m.find() ? m.group(1) : fallback;
    }

    private static void add(StringBuilder b, String k, String v) {
        try {
            if (b.length() > 0) b.append('&');
            b.append(enc(k)).append('=').append(enc(v));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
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
