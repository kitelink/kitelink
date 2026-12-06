package dev.kitelink.android.core;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.kitelink.android.model.Models;

/**
 * Lightweight REST client for mihomo's external-controller API on 127.0.0.1.
 */
public final class ClashApi {
    private final String baseUrl;
    private final String secret;

    public ClashApi(int port, String secret) {
        this.baseUrl = "http://127.0.0.1:" + port;
        this.secret = secret == null ? "" : secret;
    }

    private String request(String method, String path, String jsonBody, int timeoutMs) throws IOException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(baseUrl + path);
            conn = (HttpURLConnection) url.openConnection(Proxy.NO_PROXY);
            conn.setRequestMethod(method);
            conn.setConnectTimeout(Math.min(timeoutMs, 4000));
            conn.setReadTimeout(timeoutMs);
            if (!secret.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + secret);
            }
            if (jsonBody != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(bytes);
                }
            }
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
            String body = readStream(is);
            if (code < 200 || code >= 300) {
                String msg = "HTTP " + code;
                try {
                    JSONObject err = new JSONObject(body);
                    String m = err.optString("message", "");
                    if (!m.isEmpty()) msg = m;
                } catch (Exception ignored) {
                    if (!body.trim().isEmpty()) msg = body.trim();
                }
                throw new IOException(msg);
            }
            return body;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public String version() throws IOException {
        String raw = request("GET", "/version", null, 2500);
        try {
            return new JSONObject(raw).optString("version", "");
        } catch (Exception e) {
            return "";
        }
    }

    public boolean ping() {
        try {
            version();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public Map<String, Models.ProxyItem> proxies() throws IOException {
        String raw = request("GET", "/proxies", null, 5000);
        Map<String, Models.ProxyItem> out = new LinkedHashMap<>();
        try {
            JSONObject root = new JSONObject(raw);
            JSONObject map = root.optJSONObject("proxies");
            if (map == null) return out;
            JSONArray names = map.names();
            if (names == null) return out;
            for (int i = 0; i < names.length(); i++) {
                String key = names.optString(i);
                JSONObject o = map.optJSONObject(key);
                if (o == null) continue;
                Models.ProxyItem item = new Models.ProxyItem();
                item.name = o.optString("name", key);
                item.type = o.optString("type", "");
                item.now = o.optString("now", "");
                item.hidden = o.optBoolean("hidden", false);
                item.fixed = o.optString("fixed", "");
                if ("null".equals(item.fixed)) item.fixed = "";
                JSONArray allArr = o.optJSONArray("all");
                if (allArr != null) {
                    item.all = new ArrayList<>(allArr.length());
                    for (int j = 0; j < allArr.length(); j++) {
                        item.all.add(allArr.optString(j));
                    }
                }
                JSONArray hist = o.optJSONArray("history");
                if (hist != null && hist.length() > 0) {
                    JSONObject last = hist.optJSONObject(hist.length() - 1);
                    if (last != null && last.has("delay")) {
                        item.lastDelay = last.optInt("delay", 0);
                    }
                }
                out.put(key, item);
            }
        } catch (Exception e) {
            throw new IOException("Failed to parse proxies: " + e.getMessage(), e);
        }
        return out;
    }

    public static List<Models.ProxyItem> computeOrderedGroups(Map<String, Models.ProxyItem> all) {
        List<Models.ProxyItem> out = new ArrayList<>();
        if (all == null || all.isEmpty()) return out;
        Models.ProxyItem global = all.get("GLOBAL");
        if (global != null && global.all != null) {
            for (String name : global.all) {
                Models.ProxyItem p = all.get(name);
                if (p != null && p.all != null && !p.hidden) {
                    out.add(p);
                }
            }
            return out;
        }
        List<String> keys = new ArrayList<>(all.keySet());
        Collections.sort(keys);
        for (String k : keys) {
            Models.ProxyItem p = all.get(k);
            if (p != null && p.all != null && !"GLOBAL".equals(p.name) && !p.hidden) {
                out.add(p);
            }
        }
        return out;
    }

    public static Integer resolveDelay(Models.ProxyItem item, Map<String, Models.ProxyItem> proxies) {
        if (item == null) return null;
        Models.ProxyItem cur = item;
        int hops = 0;
        while (cur != null && cur.all != null && cur.now != null && !cur.now.isEmpty() && hops < 8) {
            Models.ProxyItem next = proxies.get(cur.now);
            if (next == null) break;
            cur = next;
            hops++;
        }
        if (cur == null || cur.all != null) return null;
        return cur.lastDelay;
    }

    public void select(String group, String node) throws IOException {
        JSONObject body = new JSONObject();
        try { body.put("name", node); } catch (Exception ignored) {}
        request("PUT", "/proxies/" + urlEncodePathSegment(group), body.toString(), 5000);
    }

    public void unfix(String group) throws IOException {
        request("DELETE", "/proxies/" + urlEncodePathSegment(group), null, 5000);
    }

    public int delayNode(String node, String testUrl, int timeoutMs) throws IOException {
        String path = "/proxies/" + urlEncodePathSegment(node)
                + "/delay?url=" + urlEncodeQuery(testUrl)
                + "&timeout=" + timeoutMs;
        String raw = request("GET", path, null, timeoutMs + 5000);
        try {
            return new JSONObject(raw).optInt("delay", 0);
        } catch (Exception e) {
            return 0;
        }
    }

    public void delayGroup(String group, String testUrl, int timeoutMs) throws IOException {
        String path = "/group/" + urlEncodePathSegment(group)
                + "/delay?url=" + urlEncodeQuery(testUrl)
                + "&timeout=" + timeoutMs;
        request("GET", path, null, timeoutMs * 3 + 5000);
    }

    public void patchMode(String mode) throws IOException {
        JSONObject body = new JSONObject();
        try { body.put("mode", mode); } catch (Exception ignored) {}
        request("PATCH", "/configs", body.toString(), 5000);
    }

    public void updateGeo() throws IOException {
        request("POST", "/configs/geo", "{}", 60000);
    }

    public Models.ConnectionsSnapshot connections() throws IOException {
        String raw = request("GET", "/connections", null, 4000);
        Models.ConnectionsSnapshot snap = new Models.ConnectionsSnapshot();
        try {
            JSONObject root = new JSONObject(raw);
            snap.downloadTotal = root.optLong("downloadTotal", 0);
            snap.uploadTotal = root.optLong("uploadTotal", 0);
            JSONArray arr = root.optJSONArray("connections");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject c = arr.optJSONObject(i);
                    if (c == null) continue;
                    Models.ConnectionItem item = new Models.ConnectionItem();
                    item.id = c.optString("id", "");
                    item.upload = c.optLong("upload", 0);
                    item.download = c.optLong("download", 0);
                    item.rule = c.optString("rule", "");
                    item.rulePayload = c.optString("rulePayload", "");
                    item.start = c.optString("start", "");
                    JSONObject meta = c.optJSONObject("metadata");
                    if (meta != null) {
                        item.host = meta.optString("host", "");
                        item.destinationIP = meta.optString("destinationIP", "");
                        item.destinationPort = meta.optString("destinationPort", "");
                        item.network = meta.optString("network", "");
                    }
                    JSONArray ch = c.optJSONArray("chains");
                    if (ch != null) {
                        for (int j = 0; j < ch.length(); j++) {
                            item.chains.add(ch.optString(j));
                        }
                    }
                    snap.connections.add(item);
                }
            }
        } catch (Exception e) {
            throw new IOException("Failed to parse connections: " + e.getMessage(), e);
        }
        return snap;
    }

    public void closeAllConnections() throws IOException {
        request("DELETE", "/connections", null, 5000);
    }

    public void closeConnection(String id) throws IOException {
        request("DELETE", "/connections/" + urlEncodePathSegment(id), null, 5000);
    }

    /**
     * Queries mihomo's DNS resolver (/dns/query) for an A record.
     * Used to probe live Tailscale MagicDNS (tailscale://Tailscale) and discover this device's 100.x IP.
     */
    public String queryDnsA(String domain) {
        if (domain == null || domain.trim().isEmpty()) return "";
        String clean = domain.trim();
        if (clean.endsWith(".")) clean = clean.substring(0, clean.length() - 1);
        try {
            String raw = request("GET", "/dns/query?name=" + urlEncodeQuery(clean) + "&type=A", null, 2500);
            JSONObject root = new JSONObject(raw);
            if (root.optInt("Status", -1) != 0) return "";
            JSONArray ans = root.optJSONArray("Answer");
            if (ans == null) return "";
            for (int i = 0; i < ans.length(); i++) {
                JSONObject item = ans.optJSONObject(i);
                if (item != null && item.optInt("type", 0) == 1) {
                    String data = item.optString("data", "").trim();
                    if (!data.isEmpty()) return data;
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private static String urlEncodePathSegment(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return s;
        }
    }

    private static String urlEncodeQuery(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    private static String readStream(InputStream is) throws IOException {
        if (is == null) return "";
        try (InputStream in = is; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }
}
