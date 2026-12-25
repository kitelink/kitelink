using System.Globalization;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace KiteCore;

// The same JSON as KiteKit writes on macOS (and kitelink-ctl on Linux), so a data folder can be copied between
// platforms. Keys this app does not know are kept.

/// <summary>One Clash/mihomo configuration the user can run: a subscription (remote) or a file they brought.</summary>
public sealed class Profile
{
    [JsonPropertyName("id")] public string Id { get; set; } = NewId();
    [JsonPropertyName("name")] public string Name { get; set; } = "Profile";
    /// <summary>The subscription link; null for a profile imported from a file.</summary>
    [JsonPropertyName("url")] public string? Url { get; set; }
    [JsonPropertyName("userAgent")] public string? UserAgent { get; set; }
    [JsonPropertyName("updatedAt")] public DateTimeOffset? UpdatedAt { get; set; }
    [JsonPropertyName("updateIntervalHours")] public int? UpdateIntervalHours { get; set; }
    [JsonPropertyName("autoUpdate")] public bool AutoUpdate { get; set; }
    [JsonPropertyName("homeURL")] public string? HomeUrl { get; set; }
    [JsonPropertyName("usage")] public SubscriptionUsage? Usage { get; set; }
    /// <summary>Group name → node name, replayed into the core when the profile becomes active.</summary>
    [JsonPropertyName("selections")] public Dictionary<string, string> Selections { get; set; } = [];
    [JsonPropertyName("updateThroughProxy")] public bool UpdateThroughProxy { get; set; }
    [JsonPropertyName("lastError")] public string? LastError { get; set; }
    [JsonExtensionData] public Dictionary<string, JsonElement>? Extra { get; set; }

    [JsonIgnore] public bool IsRemote => Url != null;

    public static string NewId()
    {
        const string chars = "abcdefghijklmnopqrstuvwxyz0123456789";
        return string.Create(10, 0, (s, _) => { for (var i = 0; i < s.Length; i++) s[i] = chars[Random.Shared.Next(chars.Length)]; });
    }
}

/// <summary><c>subscription-userinfo: upload=…; download=…; total=…; expire=…</c> (bytes and a unix time).</summary>
public sealed class SubscriptionUsage
{
    [JsonPropertyName("upload")] public long Upload { get; set; }
    [JsonPropertyName("download")] public long Download { get; set; }
    [JsonPropertyName("total")] public long? Total { get; set; }
    [JsonPropertyName("expire")] public DateTimeOffset? Expire { get; set; }

    [JsonIgnore] public long Used => Upload + Download;
    [JsonIgnore] public double? Fraction => Total is > 0 ? Math.Min(1, (double)Used / Total.Value) : null;

    public static SubscriptionUsage? Parse(string header)
    {
        var u = new SubscriptionUsage();
        var any = false;
        foreach (var part in header.Split(';'))
        {
            var kv = part.Split('=', 2, StringSplitOptions.TrimEntries);
            if (kv.Length != 2 || !long.TryParse(kv[1].Split('.')[0], NumberStyles.Integer, CultureInfo.InvariantCulture, out var n)) continue;
            any = true;
            switch (kv[0].ToLowerInvariant())
            {
                case "upload": u.Upload = n; break;
                case "download": u.Download = n; break;
                case "total": u.Total = n; break;
                case "expire": u.Expire = n > 0 ? DateTimeOffset.FromUnixTimeSeconds(n) : null; break;
            }
        }
        return any ? u : null;
    }
}

/// <summary>Settings the app owns; written into every runtime config over whatever the profile says.</summary>
public sealed class CoreSettings
{
    [JsonPropertyName("mixedPort")] public int MixedPort { get; set; } = 7890;
    [JsonPropertyName("allowLAN")] public bool AllowLan { get; set; }
    [JsonPropertyName("controllerPort")] public int ControllerPort { get; set; } = 9090;
    [JsonPropertyName("logLevel")] public string LogLevel { get; set; } = "info";
    /// <summary>rule, global or direct.</summary>
    [JsonPropertyName("mode")] public string Mode { get; set; } = "rule";
    [JsonPropertyName("ipv6")] public bool Ipv6 { get; set; }
    [JsonPropertyName("unifiedDelay")] public bool UnifiedDelay { get; set; } = true;
    [JsonPropertyName("tcpConcurrent")] public bool TcpConcurrent { get; set; } = true;
    [JsonPropertyName("latencyURL")] public string LatencyUrl { get; set; } = "https://www.gstatic.com/generate_204";
    [JsonPropertyName("latencyTimeoutMs")] public int LatencyTimeoutMs { get; set; } = 5000;
    [JsonExtensionData] public Dictionary<string, JsonElement>? Extra { get; set; }
}

/// <summary>Settings for the app shell (not the core).</summary>
public sealed class AppSettings
{
    /// <summary>The tailnet range is in the Windows default: WinINet has no idea those hosts are private.</summary>
    public const string DefaultBypass = "127.0.0.1,localhost,*.local,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16,100.64.0.0/10,*.ts.net,<local>";
    /// <summary>Providers decide what to send by the start of the User-Agent: "ClashMeta" first gets a mihomo profile.</summary>
    public const string DefaultUserAgent = "ClashMeta/1.19.34 KiteLink/0.1.0";

    [JsonPropertyName("core")] public CoreSettings Core { get; set; } = new();
    [JsonPropertyName("activeProfileID")] public string? ActiveProfileId { get; set; }
    [JsonPropertyName("systemProxy")] public bool SystemProxy { get; set; }
    [JsonPropertyName("bypass")] public string Bypass { get; set; } = DefaultBypass;
    [JsonPropertyName("launchAtLogin")] public bool LaunchAtLogin { get; set; }
    [JsonPropertyName("startProxyOnLaunch")] public bool StartProxyOnLaunch { get; set; } = true;
    [JsonPropertyName("subscriptionUserAgent")] public string SubscriptionUserAgent { get; set; } = "";
    [JsonPropertyName("autoUpdateProfiles")] public bool AutoUpdateProfiles { get; set; } = true;
    [JsonPropertyName("sidebarWidth")] public double SidebarWidth { get; set; } = 220;
    [JsonExtensionData] public Dictionary<string, JsonElement>? Extra { get; set; }

    [JsonIgnore] public string EffectiveUserAgent => string.IsNullOrWhiteSpace(SubscriptionUserAgent) ? DefaultUserAgent : SubscriptionUserAgent.Trim();
}

public static class Format
{
    /// <summary>"1.2 GB" style, for quotas and traffic.</summary>
    public static string Bytes(long n)
    {
        string[] units = ["B", "KB", "MB", "GB", "TB"];
        double v = n;
        var i = 0;
        while (v >= 1000 && i < units.Length - 1) { v /= 1024; i++; }
        return i == 0 ? $"{n} B" : string.Create(CultureInfo.InvariantCulture, $"{v.ToString(v >= 100 ? "F0" : "F1", CultureInfo.InvariantCulture)} {units[i]}");
    }

    public static string Relative(DateTimeOffset t)
    {
        var d = DateTimeOffset.UtcNow - t;
        if (d.TotalMinutes < 1) return "just now";
        if (d.TotalHours < 1) return $"{(int)d.TotalMinutes} min ago";
        if (d.TotalDays < 1) return $"{(int)d.TotalHours} h ago";
        return d.TotalDays < 60 ? $"{(int)d.TotalDays} d ago" : $"{(int)(d.TotalDays / 30)} mo ago";
    }
}
