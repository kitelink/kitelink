package dev.kitelink.android.core;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.representer.Representer;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.kitelink.android.model.Models;

/**
 * Exact Android port of kitelink-ctl's ConfigBuilder with Clash Verge Rev merge-override support
 * and mihomo gVisor TUN fd=3 configuration for Android VpnService.
 */
public final class ConfigBuilder {
    public static final String TUN_IPV4_ADDR = "172.19.0.1";
    public static final String TUN_IPV4_CIDR = "172.19.0.1/30";
    public static final String TUN_IPV4_DNS = "172.19.0.2";
    public static final String TUN_IPV6_ADDR = "fdfe:dcba:9876::1";
    public static final String TUN_IPV6_CIDR = "fdfe:dcba:9876::1/126";
    public static final String TUN_IPV6_DNS = "fdfe:dcba:9876::2";
    public static final int TUN_MTU = 9000;
    public static final int TUN_FD_IN_CHILD = 3;

    private static final String[] STRIP_KEYS = {
            "port", "socks-port", "redir-port", "tproxy-port",
            "external-controller-unix", "external-controller-pipe",
            "external-controller-cors", "external-ui", "external-ui-url",
            "external-ui-name", "external-controller-tls", "secret"
    };

    private static final String[][] SPLICES = {
            {"prepend-rules", "rules", "pre"},
            {"append-rules", "rules", "app"},
            {"prepend-proxies", "proxies", "pre"},
            {"append-proxies", "proxies", "app"},
            {"prepend-proxy-groups", "proxy-groups", "pre"},
            {"append-proxy-groups", "proxy-groups", "app"}
    };

    private static Yaml createYaml() {
        LoaderOptions lo = new LoaderOptions();
        lo.setCodePointLimit(20 * 1024 * 1024); // support large profiles up to 20MB
        lo.setMaxAliasesForCollections(500);
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setAllowUnicode(true);
        opts.setWidth(4096);
        opts.setPrettyFlow(false);
        return new Yaml(new SafeConstructor(lo), new Representer(opts), opts, lo);
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseYamlMapping(String text, String what) {
        if (text == null || text.trim().isEmpty()) {
            return new LinkedHashMap<>();
        }
        Object loaded;
        try {
            // Load via UTF-8 InputStream (UnicodeReader) to avoid SnakeYAML 2.3 StringReader surrogate-pair boundary bug
            loaded = createYaml().load(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalArgumentException("Cannot read " + what + ": " + e.getMessage(), e);
        }
        if (loaded == null) return new LinkedHashMap<>();
        if (!(loaded instanceof Map)) {
            throw new IllegalArgumentException("Cannot read " + what + ": top level must be a mapping");
        }
        return new LinkedHashMap<>((Map<String, Object>) loaded);
    }

    @SuppressWarnings("unchecked")
    private static void applyOverride(Map<String, Object> root, Map<String, Object> override) {
        for (Map.Entry<String, Object> entry : override.entrySet()) {
            String key = entry.getKey();
            Object val = entry.getValue();
            boolean handled = false;
            for (String[] sp : SPLICES) {
                if (sp[0].equals(key)) {
                    handled = true;
                    if (val instanceof List) {
                        List<Object> incoming = (List<Object>) val;
                        Object curObj = root.get(sp[1]);
                        List<Object> existing = (curObj instanceof List)
                                ? new ArrayList<>((List<Object>) curObj)
                                : new ArrayList<>();
                        List<Object> merged = new ArrayList<>(incoming.size() + existing.size());
                        if ("pre".equals(sp[2])) {
                            merged.addAll(incoming);
                            merged.addAll(existing);
                        } else {
                            merged.addAll(existing);
                            merged.addAll(incoming);
                        }
                        root.put(sp[1], merged);
                    }
                    break;
                }
            }
            if (!handled) {
                root.put(key, val);
            }
        }
    }

    @SuppressWarnings("unchecked")
    public static String buildRuntimeConfig(
            String profileYaml,
            String globalOverride,
            String profileOverride,
            Models.CoreSettings core,
            String secret,
            boolean enableTun
    ) {
        Map<String, Object> root = parseYamlMapping(profileYaml, "profile");
        if (globalOverride != null && !globalOverride.trim().isEmpty()) {
            applyOverride(root, parseYamlMapping(globalOverride, "global override"));
        }
        if (profileOverride != null && !profileOverride.trim().isEmpty()) {
            applyOverride(root, parseYamlMapping(profileOverride, "profile override"));
        }

        for (String k : STRIP_KEYS) {
            root.remove(k);
        }

        root.put("mixed-port", core.mixedPort);
        root.put("allow-lan", core.allowLAN);
        if (core.allowLAN) {
            root.put("bind-address", "*");
        } else {
            root.remove("bind-address");
        }
        root.put("mode", core.mode);
        root.put("log-level", core.logLevel);
        root.put("ipv6", core.ipv6);
        root.put("unified-delay", core.unifiedDelay);
        root.put("tcp-concurrent", core.tcpConcurrent);
        root.put("external-controller", "127.0.0.1:" + core.controllerPort);
        root.put("secret", secret);

        // Persist node selections in cache.db
        Map<String, Object> profileSec = (root.get("profile") instanceof Map)
                ? new LinkedHashMap<>((Map<String, Object>) root.get("profile"))
                : new LinkedHashMap<>();
        profileSec.put("store-selected", true);
        profileSec.put("store-fake-ip", true);
        root.put("profile", profileSec);

        // Android DNS setup (Android has no /etc/resolv.conf, so explicit bootstrap IPs are essential)
        Map<String, Object> dns = (root.get("dns") instanceof Map)
                ? new LinkedHashMap<>((Map<String, Object>) root.get("dns"))
                : new LinkedHashMap<>();
        dns.put("enable", true);
        dns.put("ipv6", core.ipv6);
        if (!dns.containsKey("enhanced-mode") || dns.get("enhanced-mode") == null) {
            dns.put("enhanced-mode", "fake-ip");
        }
        if (!dns.containsKey("fake-ip-range") || dns.get("fake-ip-range") == null) {
            dns.put("fake-ip-range", "198.18.0.1/16");
        }
        if (!dns.containsKey("default-nameserver")) {
            dns.put("default-nameserver", Arrays.asList("223.5.5.5", "119.29.29.29", "8.8.8.8"));
        }
        if (!dns.containsKey("nameserver")) {
            dns.put("nameserver", Arrays.asList("223.5.5.5", "119.29.29.29", "https://dns.alidns.com/dns-query"));
        }
        Object listenObj = dns.get("listen");
        if (listenObj != null) {
            String l = String.valueOf(listenObj).trim();
            if (l.endsWith(":53")) {
                dns.put("listen", "127.0.0.1:1053");
            }
        }
        root.put("dns", dns);

        // Ensure sniffer is enabled for accurate domain routing on TUN traffic
        if (!(root.get("sniffer") instanceof Map)) {
            Map<String, Object> sniffer = new LinkedHashMap<>();
            sniffer.put("enable", true);
            sniffer.put("override-destination", true);
            Map<String, Object> sniff = new LinkedHashMap<>();
            Map<String, Object> tls = new LinkedHashMap<>();
            tls.put("ports", Arrays.asList(443, 8443));
            Map<String, Object> http = new LinkedHashMap<>();
            http.put("ports", Arrays.asList(80, "8080-8880"));
            http.put("override-destination", true);
            Map<String, Object> quic = new LinkedHashMap<>();
            quic.put("ports", Arrays.asList(443, 8443));
            sniff.put("TLS", tls);
            sniff.put("HTTP", http);
            sniff.put("QUIC", quic);
            sniffer.put("sniff", sniff);
            root.put("sniffer", sniffer);
        }

        // Android VpnService TUN configuration (fd=3 inherited from NativeCore.nativeSpawnMihomo)
        Map<String, Object> tun = new LinkedHashMap<>();
        if (enableTun) {
            tun.put("enable", true);
            tun.put("stack", "gvisor");
            tun.put("file-descriptor", TUN_FD_IN_CHILD);
            tun.put("mtu", TUN_MTU);
            tun.put("auto-route", false);
            tun.put("auto-detect-interface", false);
            tun.put("strict-route", false);
            tun.put("dns-hijack", Arrays.asList("any:53", "tcp://any:53"));
            tun.put("inet4-address", Arrays.asList(TUN_IPV4_CIDR));
            if (core.ipv6) {
                tun.put("inet6-address", Arrays.asList(TUN_IPV6_CIDR));
            }
        } else {
            tun.put("enable", false);
        }
        root.put("tun", tun);

        return createYaml().dump(root);
    }
}
