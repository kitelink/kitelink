package dev.kitelink.android.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Models {
    public static final String APP_VERSION = "0.1.0";
    public static final String DEFAULT_USER_AGENT = "ClashMeta/1.19.34 KiteLink/0.1.0";
    public static final String DEFAULT_LATENCY_URL = "https://www.gstatic.com/generate_204";
    public static final String DEFAULT_BYPASS =
            "127.0.0.1,localhost,*.local,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16,<local>";

    public static final class CoreSettings {
        public int mixedPort = 7890;
        public int controllerPort = 9090;
        public boolean allowLAN = false;
        public String mode = "rule";
        public String logLevel = "info";
        public boolean ipv6 = false;
        public boolean unifiedDelay = true;
        public boolean tcpConcurrent = true;
        public String latencyURL = DEFAULT_LATENCY_URL;
        public int latencyTimeoutMs = 5000;

        public CoreSettings copy() {
            CoreSettings c = new CoreSettings();
            c.mixedPort = mixedPort;
            c.controllerPort = controllerPort;
            c.allowLAN = allowLAN;
            c.mode = mode;
            c.logLevel = logLevel;
            c.ipv6 = ipv6;
            c.unifiedDelay = unifiedDelay;
            c.tcpConcurrent = tcpConcurrent;
            c.latencyURL = latencyURL;
            c.latencyTimeoutMs = latencyTimeoutMs;
            return c;
        }

        public static CoreSettings fromJson(JSONObject o) {
            CoreSettings c = new CoreSettings();
            if (o == null) return c;
            c.mixedPort = o.optInt("mixedPort", c.mixedPort);
            c.controllerPort = o.optInt("controllerPort", c.controllerPort);
            c.allowLAN = o.optBoolean("allowLAN", c.allowLAN);
            c.mode = o.optString("mode", c.mode);
            c.logLevel = o.optString("logLevel", c.logLevel);
            c.ipv6 = o.optBoolean("ipv6", c.ipv6);
            c.unifiedDelay = o.optBoolean("unifiedDelay", c.unifiedDelay);
            c.tcpConcurrent = o.optBoolean("tcpConcurrent", c.tcpConcurrent);
            c.latencyURL = o.optString("latencyURL", c.latencyURL);
            c.latencyTimeoutMs = o.optInt("latencyTimeoutMs", c.latencyTimeoutMs);
            if (c.mode == null || c.mode.isEmpty()) c.mode = "rule";
            if (c.logLevel == null || c.logLevel.isEmpty()) c.logLevel = "info";
            if (c.latencyURL == null || c.latencyURL.isEmpty()) c.latencyURL = DEFAULT_LATENCY_URL;
            return c;
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("mixedPort", mixedPort);
                o.put("controllerPort", controllerPort);
                o.put("allowLAN", allowLAN);
                o.put("mode", mode);
                o.put("logLevel", logLevel);
                o.put("ipv6", ipv6);
                o.put("unifiedDelay", unifiedDelay);
                o.put("tcpConcurrent", tcpConcurrent);
                o.put("latencyURL", latencyURL);
                o.put("latencyTimeoutMs", latencyTimeoutMs);
            } catch (Exception ignored) {}
            return o;
        }
    }

    public static final class AppSettings {
        public String activeProfileID = "";
        public boolean autoUpdateProfiles = true;
        public String bypass = DEFAULT_BYPASS;
        public String subscriptionUserAgent = "";
        public boolean systemProxy = false;
        public List<String> bypassApps = new ArrayList<>();
        public CoreSettings core = new CoreSettings();

        public AppSettings copy() {
            AppSettings s = new AppSettings();
            s.activeProfileID = activeProfileID;
            s.autoUpdateProfiles = autoUpdateProfiles;
            s.bypass = bypass;
            s.subscriptionUserAgent = subscriptionUserAgent;
            s.systemProxy = systemProxy;
            s.bypassApps = new ArrayList<>(bypassApps);
            s.core = core.copy();
            return s;
        }

        public static AppSettings fromJson(JSONObject o) {
            AppSettings s = new AppSettings();
            if (o == null) return s;
            String aid = o.optString("activeProfileID", "");
            s.activeProfileID = "null".equals(aid) ? "" : aid;
            s.autoUpdateProfiles = o.optBoolean("autoUpdateProfiles", true);
            s.bypass = o.optString("bypass", DEFAULT_BYPASS);
            s.subscriptionUserAgent = o.optString("subscriptionUserAgent", "");
            s.systemProxy = o.optBoolean("systemProxy", false);
            JSONArray ba = o.optJSONArray("bypassApps");
            if (ba != null) {
                for (int i = 0; i < ba.length(); i++) {
                    String pkg = ba.optString(i, "");
                    if (!pkg.isEmpty()) s.bypassApps.add(pkg);
                }
            }
            s.core = CoreSettings.fromJson(o.optJSONObject("core"));
            return s;
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("activeProfileID", activeProfileID != null && !activeProfileID.isEmpty() ? activeProfileID : JSONObject.NULL);
                o.put("autoUpdateProfiles", autoUpdateProfiles);
                o.put("bypass", bypass);
                o.put("subscriptionUserAgent", subscriptionUserAgent);
                o.put("systemProxy", systemProxy);
                JSONArray ba = new JSONArray();
                for (String pkg : bypassApps) ba.put(pkg);
                o.put("bypassApps", ba);
                o.put("core", core.toJson());
            } catch (Exception ignored) {}
            return o;
        }
    }

    public static final class UsageInfo {
        public long upload;
        public long download;
        public long total;
        public String expire = "";

        public static UsageInfo fromJson(JSONObject o) {
            if (o == null) return null;
            UsageInfo u = new UsageInfo();
            u.upload = o.optLong("upload", 0);
            u.download = o.optLong("download", 0);
            u.total = o.optLong("total", 0);
            u.expire = o.optString("expire", "");
            if ("null".equals(u.expire)) u.expire = "";
            return u;
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("upload", upload);
                o.put("download", download);
                if (total > 0) o.put("total", total);
                if (expire != null && !expire.isEmpty()) o.put("expire", expire);
            } catch (Exception ignored) {}
            return o;
        }
    }

    public static final class ProfileMeta {
        public String id = "";
        public String name = "";
        public String url = "";
        public String homeURL = "";
        public boolean autoUpdate = true;
        public int updateIntervalHours = 24;
        public boolean updateThroughProxy = false;
        public String userAgent = "";
        public String updatedAt = "";
        public String lastError = "";
        public UsageInfo usage;
        public Map<String, String> selections = new LinkedHashMap<>();

        public boolean isRemote() {
            return url != null && !url.trim().isEmpty();
        }

        public static ProfileMeta fromJson(JSONObject o) {
            ProfileMeta p = new ProfileMeta();
            if (o == null) return p;
            p.id = o.optString("id", "");
            p.name = o.optString("name", "Profile");
            p.url = cleanStr(o.optString("url", ""));
            p.homeURL = cleanStr(o.optString("homeURL", ""));
            p.autoUpdate = o.optBoolean("autoUpdate", true);
            p.updateIntervalHours = o.optInt("updateIntervalHours", 24);
            p.updateThroughProxy = o.optBoolean("updateThroughProxy", false);
            p.userAgent = cleanStr(o.optString("userAgent", ""));
            p.updatedAt = cleanStr(o.optString("updatedAt", ""));
            p.lastError = cleanStr(o.optString("lastError", ""));
            p.usage = UsageInfo.fromJson(o.optJSONObject("usage"));
            JSONObject sel = o.optJSONObject("selections");
            if (sel != null) {
                JSONArray names = sel.names();
                if (names != null) {
                    for (int i = 0; i < names.length(); i++) {
                        String k = names.optString(i);
                        String v = sel.optString(k, "");
                        if (!k.isEmpty() && !v.isEmpty()) p.selections.put(k, v);
                    }
                }
            }
            return p;
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("name", name);
                if (!url.isEmpty()) o.put("url", url);
                if (!homeURL.isEmpty()) o.put("homeURL", homeURL);
                o.put("autoUpdate", autoUpdate);
                if (updateIntervalHours > 0) o.put("updateIntervalHours", updateIntervalHours);
                o.put("updateThroughProxy", updateThroughProxy);
                if (!userAgent.isEmpty()) o.put("userAgent", userAgent);
                if (!updatedAt.isEmpty()) o.put("updatedAt", updatedAt);
                if (!lastError.isEmpty()) o.put("lastError", lastError);
                if (usage != null) o.put("usage", usage.toJson());
                JSONObject sel = new JSONObject();
                for (Map.Entry<String, String> e : selections.entrySet()) {
                    sel.put(e.getKey(), e.getValue());
                }
                o.put("selections", sel);
            } catch (Exception ignored) {}
            return o;
        }

        private static String cleanStr(String s) {
            return (s == null || "null".equals(s)) ? "" : s;
        }
    }

    public static final class ProxyItem {
        public String name = "";
        public String type = "";
        public String now = "";
        public List<String> all; // non-null if group
        public boolean hidden = false;
        public String fixed = "";
        public Integer lastDelay; // null if untested, 0 if timeout, >0 ms

        public boolean isGroup() {
            return all != null;
        }
    }

    public static final class ConnectionItem {
        public String id = "";
        public String host = "";
        public String destinationIP = "";
        public String destinationPort = "";
        public String network = "";
        public String rule = "";
        public String rulePayload = "";
        public List<String> chains = new ArrayList<>();
        public long upload;
        public long download;
        public String start = "";

        public String hostLabel() {
            String h = (host != null && !host.isEmpty()) ? host : (destinationIP != null && !destinationIP.isEmpty() ? destinationIP : "?");
            return destinationPort != null && !destinationPort.isEmpty() ? (h + ":" + destinationPort) : h;
        }

        public String viaLabel() {
            return chains != null && !chains.isEmpty() ? chains.get(0) : "";
        }
    }

    public static final class ConnectionsSnapshot {
        public long downloadTotal;
        public long uploadTotal;
        public List<ConnectionItem> connections = new ArrayList<>();
    }

    public static final class LogEntry {
        public final String type;
        public final String payload;

        public LogEntry(String type, String payload) {
            this.type = type;
            this.payload = payload;
        }
    }
}
