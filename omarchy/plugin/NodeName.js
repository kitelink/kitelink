.pragma library

// Exact JavaScript port of KiteKit's NodeName.swift + formatting helpers.

var KEYWORDS = [
  ["香港", "HK"], ["Hong Kong", "HK"], ["HongKong", "HK"], ["HK", "HK"], ["港", "HK"],
  ["台湾", "TW"], ["台灣", "TW"], ["Taiwan", "TW"], ["TW", "TW"], ["台", "TW"],
  ["日本", "JP"], ["Japan", "JP"], ["Tokyo", "JP"], ["Osaka", "JP"], ["JP", "JP"], ["日", "JP"],
  ["新加坡", "SG"], ["狮城", "SG"], ["Singapore", "SG"], ["SG", "SG"], ["新", "SG"],
  ["美国", "US"], ["美國", "US"], ["United States", "US"], ["USA", "US"], ["US", "US"], ["美", "US"],
  ["韩国", "KR"], ["韓國", "KR"], ["Korea", "KR"], ["Seoul", "KR"], ["KR", "KR"], ["韩", "KR"],
  ["英国", "GB"], ["英國", "GB"], ["United Kingdom", "GB"], ["London", "GB"], ["UK", "GB"],
  ["德国", "DE"], ["德國", "DE"], ["Germany", "DE"], ["Frankfurt", "DE"], ["DE", "DE"],
  ["法国", "FR"], ["法國", "FR"], ["France", "FR"], ["Paris", "FR"], ["FR", "FR"],
  ["加拿大", "CA"], ["Canada", "CA"], ["CA", "CA"],
  ["澳洲", "AU"], ["澳大利亚", "AU"], ["Australia", "AU"], ["Sydney", "AU"], ["AU", "AU"],
  ["荷兰", "NL"], ["Netherlands", "NL"], ["Amsterdam", "NL"], ["NL", "NL"],
  ["俄罗斯", "RU"], ["Russia", "RU"], ["Moscow", "RU"], ["RU", "RU"],
  ["印度", "IN"], ["India", "IN"], ["Mumbai", "IN"],
  ["巴西", "BR"], ["Brazil", "BR"], ["BR", "BR"],
  ["迪拜", "AE"], ["阿联酋", "AE"], ["Dubai", "AE"], ["UAE", "AE"], ["AE", "AE"],
  ["土耳其", "TR"], ["Turkey", "TR"], ["Türkiye", "TR"], ["TR", "TR"],
  ["阿根廷", "AR"], ["Argentina", "AR"], ["AR", "AR"],
  ["墨西哥", "MX"], ["Mexico", "MX"], ["MX", "MX"],
  ["智利", "CL"], ["Chile", "CL"], ["CL", "CL"],
  ["越南", "VN"], ["Vietnam", "VN"], ["VN", "VN"],
  ["泰国", "TH"], ["Thailand", "TH"], ["TH", "TH"],
  ["菲律宾", "PH"], ["Philippines", "PH"], ["PH", "PH"],
  ["马来西亚", "MY"], ["Malaysia", "MY"], ["MY", "MY"],
  ["印尼", "ID"], ["Indonesia", "ID"],
  ["瑞士", "CH"], ["Switzerland", "CH"], ["CH", "CH"],
  ["瑞典", "SE"], ["Sweden", "SE"], ["SE", "SE"],
  ["西班牙", "ES"], ["Spain", "ES"], ["ES", "ES"],
  ["意大利", "IT"], ["Italy", "IT"],
  ["波兰", "PL"], ["Poland", "PL"], ["PL", "PL"],
  ["爱尔兰", "IE"], ["Ireland", "IE"], ["IE", "IE"],
  ["南非", "ZA"], ["South Africa", "ZA"], ["ZA", "ZA"],
  ["以色列", "IL"], ["Israel", "IL"], ["IL", "IL"],
  ["芬兰", "FI"], ["Finland", "FI"], ["FI", "FI"],
  ["中国", "CN"], ["China", "CN"], ["CN", "CN"]
];

function flagForRegion(region) {
  if (!region || region.length !== 2) return "";
  var up = region.toUpperCase();
  var a = up.charCodeAt(0);
  var b = up.charCodeAt(1);
  if (a < 65 || a > 90 || b < 65 || b > 90) return "";
  return String.fromCodePoint(0x1F1E6 + (a - 65), 0x1F1E6 + (b - 65));
}

function isRegionalIndicator(cp) {
  return cp >= 0x1F1E6 && cp <= 0x1F1FF;
}

function leadingFlag(s) {
  for (var i = 0; i < s.length; ) {
    var cp1 = s.codePointAt(i);
    var len1 = cp1 > 0xFFFF ? 2 : 1;
    if (isRegionalIndicator(cp1) && i + len1 < s.length) {
      var cp2 = s.codePointAt(i + len1);
      var len2 = cp2 > 0xFFFF ? 2 : 1;
      if (isRegionalIndicator(cp2)) {
        var code = String.fromCharCode(cp1 - 0x1F1E6 + 65) + String.fromCharCode(cp2 - 0x1F1E6 + 65);
        var lead = s.slice(0, i);
        var onlyLead = /^[ \[]*$/.test(lead);
        if (onlyLead) {
          var end = i + len1 + len2;
          if (end < s.length && s.charAt(end) === "]") end += 1;
          return { code: code, stripEnd: end };
        }
        return { code: code, stripEnd: 0 };
      }
    }
    i += len1;
  }
  return null;
}

function regionByKeyword(s) {
  var leadMatch = /^([A-Z]{2})([^A-Za-z])/.exec(s);
  if (leadMatch) {
    var c = leadMatch[1];
    if (c === "UK") return "GB";
    return c;
  }
  var lower = s.toLowerCase();
  for (var i = 0; i < KEYWORDS.length; i++) {
    var k = KEYWORDS[i][0];
    var code = KEYWORDS[i][1];
    var isCjk = k.charCodeAt(0) > 0x2E7F;
    if (isCjk) {
      if (k.length > 1 && s.indexOf(k) !== -1) return code;
    } else if (k.length > 2) {
      if (lower.indexOf(k.toLowerCase()) !== -1) return code;
    }
  }
  var words = s.split(/[^A-Za-z0-9]+/);
  for (var j = 0; j < KEYWORDS.length; j++) {
    var k2 = KEYWORDS[j][0];
    if (k2.length === 2 && k2.charCodeAt(0) < 0x80) {
      if (words.indexOf(k2) !== -1) return KEYWORDS[j][1];
    }
  }
  if (s.length <= 6) {
    for (var m = 0; m < KEYWORDS.length; m++) {
      var k1 = KEYWORDS[m][0];
      if (k1.length === 1 && s.indexOf(k1) !== -1) return KEYWORDS[m][1];
    }
  }
  return "";
}

function parse(raw) {
  var s = String(raw || "");
  var rest = s;
  var region = "";
  var lf = leadingFlag(s);
  if (lf) {
    region = lf.code;
    if (lf.stripEnd > 0) rest = s.slice(lf.stripEnd);
  } else {
    region = regionByKeyword(s);
  }
  var title = rest.trim();
  var flag = flagForRegion(region);
  return {
    raw: s,
    region: region,
    flag: flag,
    title: title || s,
    display: flag ? (flag + " " + (title || s)) : (title || s)
  };
}

function typeLabel(t) {
  switch (String(t || "")) {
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
    default: return String(t || "").toLowerCase();
  }
}

function isAutomatic(t) {
  return t === "URLTest" || t === "Fallback" || t === "LoadBalance";
}

function isBuiltin(t) {
  return t === "Direct" || t === "Reject" || t === "RejectDrop" || t === "Compatible" || t === "Pass";
}

function formatBytes(n) {
  var v = Number(n || 0);
  if (!isFinite(v) || v < 0) v = 0;
  var units = ["B", "KB", "MB", "GB", "TB"];
  var i = 0;
  while (v >= 1000 && i < units.length - 1) {
    v /= 1024;
    i++;
  }
  if (i === 0) return Math.round(v) + " B";
  return (v >= 100 ? v.toFixed(0) : v.toFixed(1)) + " " + units[i];
}

function formatRate(n) {
  return formatBytes(n) + "/s";
}

function relativeTime(isoStr) {
  if (!isoStr) return "";
  var d = new Date(isoStr);
  if (isNaN(d.getTime())) return "";
  var sec = Math.max(0, Math.floor((Date.now() - d.getTime()) / 1000));
  if (sec < 60) return "just now";
  var min = Math.floor(sec / 60);
  if (min < 60) return min + "m ago";
  var hr = Math.floor(min / 60);
  if (hr < 48) return hr + "h ago";
  var days = Math.floor(hr / 24);
  return days + "d ago";
}

function shortDate(isoStr) {
  if (!isoStr) return "";
  var d = new Date(isoStr);
  if (isNaN(d.getTime())) return "";
  var y = d.getFullYear();
  var m = String(d.getMonth() + 1).padStart(2, "0");
  var day = String(d.getDate()).padStart(2, "0");
  return y + "-" + m + "-" + day;
}
