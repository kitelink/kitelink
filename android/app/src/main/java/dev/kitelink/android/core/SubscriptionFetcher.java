package dev.kitelink.android.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Pattern;

import dev.kitelink.android.model.Models;

/**
 * Fetches Clash/mihomo subscription URLs and parses Subscription-Userinfo & Content-Disposition headers.
 */
public final class SubscriptionFetcher {
    private static final Pattern CLASH_KEY_PATTERN =
            Pattern.compile("(?m)^(proxies|proxy-providers|proxy-groups):");
    private static final Pattern BASE64_PATTERN =
            Pattern.compile("^[A-Za-z0-9+/=\\s_-]+$");

    public static final class FetchResult {
        public String text = "";
        public String name = "";
        public Models.UsageInfo usage;
        public int updateIntervalHours;
        public String homeURL = "";
    }

    public static void validateProfileText(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("The provider returned nothing.");
        }
        String head = text.substring(0, Math.min(4096, text.length())).toLowerCase(Locale.US);
        if (head.contains("<html") || head.contains("<!doctype")) {
            throw new IllegalArgumentException("The link did not return a Clash profile: it is a web page.");
        }
        if (!CLASH_KEY_PATTERN.matcher(text).find()) {
            String compact = text.trim();
            if (compact.length() > 32 && BASE64_PATTERN.matcher(compact).matches()) {
                throw new IllegalArgumentException("The link returned a base64 share-link list; ask the provider for a Clash link.");
            }
            throw new IllegalArgumentException("The link did not return a Clash profile: no proxies in it.");
        }
    }

    public static FetchResult fetch(String rawUrl, String userAgent, Integer localProxyPort) throws IOException {
        String trimmed = rawUrl == null ? "" : rawUrl.trim();
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (Exception e) {
            throw new IOException("That is not a valid HTTP(S) link.");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.US);
        if ((!"http".equals(scheme) && !"https".equals(scheme)) || uri.getHost() == null) {
            throw new IOException("That is not a valid HTTP(S) link.");
        }

        Proxy proxy = (localProxyPort != null && localProxyPort > 0)
                ? new Proxy(Proxy.Type.HTTP, new InetSocketAddress("127.0.0.1", localProxyPort))
                : Proxy.NO_PROXY;

        HttpURLConnection conn = null;
        try {
            URL url = new URL(trimmed);
            conn = (HttpURLConnection) url.openConnection(proxy);
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", (userAgent != null && !userAgent.isEmpty()) ? userAgent : Models.DEFAULT_USER_AGENT);
            int code = conn.getResponseCode();
            if (code >= 400) {
                throw new IOException("The provider answered HTTP " + code + ".");
            }
            String text;
            try (InputStream is = conn.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = is.read(buf)) > 0) out.write(buf, 0, n);
                text = out.toString(StandardCharsets.UTF_8.name());
            }
            validateProfileText(text);

            FetchResult res = new FetchResult();
            res.text = text;
            Map<String, List<String>> headers = conn.getHeaderFields();
            if (headers != null) {
                for (Map.Entry<String, List<String>> e : headers.entrySet()) {
                    if (e.getKey() == null || e.getValue() == null || e.getValue().isEmpty()) continue;
                    String k = e.getKey().toLowerCase(Locale.US);
                    String v = e.getValue().get(0);
                    if ("content-disposition".equals(k)) {
                        String n = parseContentDisposition(v);
                        if (n != null) res.name = n;
                    } else if ("subscription-userinfo".equals(k)) {
                        res.usage = parseUsageHeader(v);
                    } else if ("profile-update-interval".equals(k)) {
                        try {
                            int h = Integer.parseInt(v.trim());
                            if (h > 0) res.updateIntervalHours = h;
                        } catch (Exception ignored) {}
                    } else if ("profile-web-page-url".equals(k)) {
                        if (v != null && !v.trim().isEmpty()) res.homeURL = v.trim();
                    }
                }
            }
            return res;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static Models.UsageInfo parseUsageHeader(String header) {
        if (header == null || header.isEmpty()) return null;
        Models.UsageInfo u = new Models.UsageInfo();
        boolean any = false;
        for (String part : header.split(";")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            String k = part.substring(0, eq).trim().toLowerCase(Locale.US);
            String v = part.substring(eq + 1).trim();
            int dot = v.indexOf('.');
            if (dot > 0) v = v.substring(0, dot);
            long n;
            try {
                n = Long.parseLong(v);
            } catch (Exception e) {
                continue;
            }
            any = true;
            if ("upload".equals(k)) u.upload = n;
            else if ("download".equals(k)) u.download = n;
            else if ("total".equals(k)) u.total = n;
            else if ("expire".equals(k) && n > 0) {
                SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
                u.expire = fmt.format(new Date(n * 1000L));
            }
        }
        return any ? u : null;
    }

    public static String parseContentDisposition(String header) {
        if (header == null) return null;
        String name = null;
        for (String part : header.split(";")) {
            String p = part.trim();
            String pl = p.toLowerCase(Locale.US);
            if (pl.startsWith("filename*=")) {
                String v = p.substring("filename*=".length());
                int idx = v.indexOf("''");
                if (idx >= 0) v = v.substring(idx + 2);
                try { name = URLDecoder.decode(v, "UTF-8"); } catch (Exception e) { name = v; }
                break;
            } else if (pl.startsWith("filename=") && name == null) {
                String v = p.substring("filename=".length()).replace("\"", "");
                try { name = URLDecoder.decode(v, "UTF-8"); } catch (Exception e) { name = v; }
            }
        }
        if (name == null) return null;
        name = name.trim();
        for (String ext : new String[]{".yaml", ".yml", ".txt"}) {
            if (name.toLowerCase(Locale.US).endsWith(ext)) {
                name = name.substring(0, name.length() - ext.length());
                break;
            }
        }
        return name.isEmpty() ? null : name;
    }
}
