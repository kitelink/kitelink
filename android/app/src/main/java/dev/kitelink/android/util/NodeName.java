package dev.kitelink.android.util;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Exact Java port of KiteLink's NodeName.js + formatting helpers.
 */
public final class NodeName {
    private static final String[][] KEYWORDS = {
            {"香港", "HK"}, {"Hong Kong", "HK"}, {"HongKong", "HK"}, {"HK", "HK"}, {"港", "HK"},
            {"台湾", "TW"}, {"台灣", "TW"}, {"Taiwan", "TW"}, {"TW", "TW"}, {"台", "TW"},
            {"日本", "JP"}, {"Japan", "JP"}, {"Tokyo", "JP"}, {"Osaka", "JP"}, {"JP", "JP"}, {"日", "JP"},
            {"新加坡", "SG"}, {"狮城", "SG"}, {"Singapore", "SG"}, {"SG", "SG"}, {"新", "SG"},
            {"美国", "US"}, {"美國", "US"}, {"United States", "US"}, {"USA", "US"}, {"US", "US"}, {"美", "US"},
            {"韩国", "KR"}, {"韓國", "KR"}, {"Korea", "KR"}, {"Seoul", "KR"}, {"KR", "KR"}, {"韩", "KR"},
            {"英国", "GB"}, {"英國", "GB"}, {"United Kingdom", "GB"}, {"London", "GB"}, {"UK", "GB"},
            {"德国", "DE"}, {"德國", "DE"}, {"Germany", "DE"}, {"Frankfurt", "DE"}, {"DE", "DE"},
            {"法国", "FR"}, {"法國", "FR"}, {"France", "FR"}, {"Paris", "FR"}, {"FR", "FR"},
            {"加拿大", "CA"}, {"Canada", "CA"}, {"CA", "CA"},
            {"澳洲", "AU"}, {"澳大利亚", "AU"}, {"Australia", "AU"}, {"Sydney", "AU"}, {"AU", "AU"},
            {"荷兰", "NL"}, {"Netherlands", "NL"}, {"Amsterdam", "NL"}, {"NL", "NL"},
            {"俄罗斯", "RU"}, {"Russia", "RU"}, {"Moscow", "RU"}, {"RU", "RU"},
            {"印度", "IN"}, {"India", "IN"}, {"Mumbai", "IN"},
            {"巴西", "BR"}, {"Brazil", "BR"}, {"BR", "BR"},
            {"迪拜", "AE"}, {"阿联酋", "AE"}, {"Dubai", "AE"}, {"UAE", "AE"}, {"AE", "AE"},
            {"土耳其", "TR"}, {"Turkey", "TR"}, {"Türkiye", "TR"}, {"TR", "TR"},
            {"阿根廷", "AR"}, {"Argentina", "AR"}, {"AR", "AR"},
            {"墨西哥", "MX"}, {"Mexico", "MX"}, {"MX", "MX"},
            {"智利", "CL"}, {"Chile", "CL"}, {"CL", "CL"},
            {"越南", "VN"}, {"Vietnam", "VN"}, {"VN", "VN"},
            {"泰国", "TH"}, {"Thailand", "TH"}, {"TH", "TH"},
            {"菲律宾", "PH"}, {"Philippines", "PH"}, {"PH", "PH"},
            {"马来西亚", "MY"}, {"Malaysia", "MY"}, {"MY", "MY"},
            {"印尼", "ID"}, {"Indonesia", "ID"},
            {"瑞士", "CH"}, {"Switzerland", "CH"}, {"CH", "CH"},
            {"瑞典", "SE"}, {"Sweden", "SE"}, {"SE", "SE"},
            {"西班牙", "ES"}, {"Spain", "ES"}, {"ES", "ES"},
            {"意大利", "IT"}, {"Italy", "IT"},
            {"波兰", "PL"}, {"Poland", "PL"}, {"PL", "PL"},
            {"爱尔兰", "IE"}, {"Ireland", "IE"}, {"IE", "IE"},
            {"南非", "ZA"}, {"South Africa", "ZA"}, {"ZA", "ZA"},
            {"以色列", "IL"}, {"Israel", "IL"}, {"IL", "IL"},
            {"芬兰", "FI"}, {"Finland", "FI"}, {"FI", "FI"},
            {"中国", "CN"}, {"China", "CN"}, {"CN", "CN"}
    };

    private static final Pattern LEAD_CODE_PATTERN = Pattern.compile("^([A-Z]{2})([^A-Za-z])");
    private static final Pattern ONLY_LEAD_PATTERN = Pattern.compile("^[ \\[]*$");

    public static final class Parsed {
        public final String raw;
        public final String region;
        public final String flag;
        public final String title;
        public final String display;

        public Parsed(String raw, String region, String flag, String title) {
            this.raw = raw;
            this.region = region;
            this.flag = flag;
            this.title = title;
            this.display = !flag.isEmpty() ? (flag + " " + title) : title;
        }
    }

    private static boolean isRegionalIndicator(int cp) {
        return cp >= 0x1F1E6 && cp <= 0x1F1FF;
    }

    public static String flagForRegion(String region) {
        if (region == null || region.length() != 2) return "";
        String up = region.toUpperCase(Locale.US);
        char a = up.charAt(0);
        char b = up.charAt(1);
        if (a < 'A' || a > 'Z' || b < 'A' || b > 'Z') return "";
        return new String(Character.toChars(0x1F1E6 + (a - 'A')))
                + new String(Character.toChars(0x1F1E6 + (b - 'A')));
    }

    private static final class FlagMatch {
        final String code;
        final int stripEnd;
        FlagMatch(String code, int stripEnd) {
            this.code = code;
            this.stripEnd = stripEnd;
        }
    }

    private static FlagMatch leadingFlag(String s) {
        int i = 0;
        while (i < s.length()) {
            int cp1 = s.codePointAt(i);
            int len1 = Character.charCount(cp1);
            if (isRegionalIndicator(cp1) && i + len1 < s.length()) {
                int cp2 = s.codePointAt(i + len1);
                int len2 = Character.charCount(cp2);
                if (isRegionalIndicator(cp2)) {
                    String code = "" + (char) (cp1 - 0x1F1E6 + 'A') + (char) (cp2 - 0x1F1E6 + 'A');
                    String lead = s.substring(0, i);
                    if (ONLY_LEAD_PATTERN.matcher(lead).matches()) {
                        int end = i + len1 + len2;
                        if (end < s.length() && s.charAt(end) == ']') end += 1;
                        return new FlagMatch(code, end);
                    }
                    return new FlagMatch(code, 0);
                }
            }
            i += len1;
        }
        return null;
    }

    private static String regionByKeyword(String s) {
        Matcher m = LEAD_CODE_PATTERN.matcher(s);
        if (m.find()) {
            String c = m.group(1);
            return "UK".equals(c) ? "GB" : c;
        }
        String lower = s.toLowerCase(Locale.US);
        for (String[] pair : KEYWORDS) {
            String k = pair[0];
            String code = pair[1];
            boolean isCjk = k.charAt(0) > 0x2E7F;
            if (isCjk) {
                if (k.length() > 1 && s.contains(k)) return code;
            } else if (k.length() > 2) {
                if (lower.contains(k.toLowerCase(Locale.US))) return code;
            }
        }
        String[] words = s.split("[^A-Za-z0-9]+");
        for (String[] pair : KEYWORDS) {
            String k = pair[0];
            if (k.length() == 2 && k.charAt(0) < 0x80) {
                for (String w : words) {
                    if (k.equals(w)) return pair[1];
                }
            }
        }
        if (s.length() <= 6) {
            for (String[] pair : KEYWORDS) {
                String k = pair[0];
                if (k.length() == 1 && s.contains(k)) return pair[1];
            }
        }
        return "";
    }

    public static Parsed parse(String raw) {
        String s = raw == null ? "" : raw;
        String rest = s;
        String region = "";
        FlagMatch lf = leadingFlag(s);
        if (lf != null) {
            region = lf.code;
            if (lf.stripEnd > 0 && lf.stripEnd <= s.length()) {
                rest = s.substring(lf.stripEnd);
            }
        } else {
            region = regionByKeyword(s);
        }
        String title = rest.trim();
        if (title.isEmpty()) title = s;
        String flag = flagForRegion(region);
        return new Parsed(s, region, flag, title);
    }

    public static String typeLabel(String t) {
        if (t == null) return "";
        switch (t) {
            case "Shadowsocks": return "ss";
            case "ShadowsocksR": return "ssr";
            case "Vmess": return "vmess";
            case "Vless": return "vless";
            case "Trojan": return "trojan";
            case "Hysteria": return "hy";
            case "Hysteria2": return "hy2";
            case "AnyTLS": return "anytls";
            case "Mieru": return "mieru";
            case "Tuic": return "tuic";
            case "WireGuard": return "wg";
            case "Socks5": return "socks";
            case "Http": return "http";
            case "Ssh": return "ssh";
            case "Snell": return "snell";
            case "Direct": return "direct";
            case "Reject":
            case "RejectDrop": return "reject";
            case "Selector": return "select";
            case "URLTest": return "auto";
            case "Fallback": return "fallback";
            case "LoadBalance": return "balance";
            case "Relay": return "relay";
            default: return t.toLowerCase(Locale.US);
        }
    }

    public static boolean isAutomatic(String t) {
        return "URLTest".equals(t) || "Fallback".equals(t) || "LoadBalance".equals(t);
    }

    public static boolean isBuiltin(String t) {
        return "Direct".equals(t) || "Reject".equals(t) || "RejectDrop".equals(t)
                || "Compatible".equals(t) || "Pass".equals(t);
    }

    public static String formatBytes(double n) {
        double v = Double.isFinite(n) && n >= 0 ? n : 0;
        String[] units = {"B", "KB", "MB", "GB", "TB"};
        int i = 0;
        while (v >= 1000 && i < units.length - 1) {
            v /= 1024.0;
            i++;
        }
        if (i == 0) return Math.round(v) + " B";
        return String.format(Locale.US, v >= 100 ? "%.0f %s" : "%.1f %s", v, units[i]);
    }

    public static String formatRate(double n) {
        return formatBytes(n) + "/s";
    }

    public static String nowIso() {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return fmt.format(new Date());
    }

    public static Date parseIso(String isoStr) {
        if (isoStr == null || isoStr.isEmpty()) return null;
        try {
            String s = isoStr.trim();
            if (s.endsWith("Z")) {
                SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
                fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
                return fmt.parse(s);
            }
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
            return fmt.parse(s.substring(0, Math.min(19, s.length())));
        } catch (Exception e) {
            return null;
        }
    }

    public static String relativeTime(String isoStr) {
        Date d = parseIso(isoStr);
        if (d == null) return "";
        long sec = Math.max(0, (System.currentTimeMillis() - d.getTime()) / 1000L);
        if (sec < 60) return "just now";
        long min = sec / 60;
        if (min < 60) return min + "m ago";
        long hr = min / 60;
        if (hr < 48) return hr + "h ago";
        return (hr / 24) + "d ago";
    }

    public static String shortDate(String isoStr) {
        if (isoStr == null || isoStr.length() < 10) return "";
        return isoStr.substring(0, 10);
    }
}
