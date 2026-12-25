using System.Net;
using System.Text;
using System.Text.RegularExpressions;

namespace KiteCore;

/// <summary>What a provider answered: the YAML plus the headers Clash clients agree on.</summary>
public sealed record SubscriptionResponse(string Text, string? Name, SubscriptionUsage? Usage, int? UpdateIntervalHours, string? HomeUrl);

public static partial class Subscription
{
    /// <summary>Fetches a subscription. <paramref name="proxyPort"/> routes the request through the local mixed port.</summary>
    public static async Task<SubscriptionResponse> Fetch(string url, string userAgent, int? proxyPort = null, int timeoutSeconds = 30)
    {
        if (!Uri.TryCreate(url.Trim(), UriKind.Absolute, out var u) || u.Scheme is not ("http" or "https")) throw new KiteException("That is not a link.");
        using var handler = new SocketsHttpHandler
        {
            // Never the system proxy: that may be this very app.
            UseProxy = proxyPort != null,
            Proxy = proxyPort is { } p ? new WebProxy("127.0.0.1", p) : null,
            AutomaticDecompression = DecompressionMethods.All,
        };
        using var http = new HttpClient(handler) { Timeout = TimeSpan.FromSeconds(timeoutSeconds) };
        http.DefaultRequestHeaders.TryAddWithoutValidation("User-Agent", userAgent);
        HttpResponseMessage r;
        byte[] body;
        try
        {
            r = await http.GetAsync(u);
            if ((int)r.StatusCode >= 400) throw new KiteException($"The provider answered HTTP {(int)r.StatusCode}.");
            body = await r.Content.ReadAsByteArrayAsync();
        }
        catch (TaskCanceledException) { throw new KiteException("The provider did not answer in time."); }
        catch (HttpRequestException e) { throw new KiteException($"Cannot reach the provider: {e.InnerException?.Message ?? e.Message}"); }
        if (body.Length == 0) throw new KiteException("The provider returned nothing.");
        var text = Encoding.UTF8.GetString(body);
        Validate(text);
        string? H(string n) => r.Headers.TryGetValues(n, out var v) || r.Content.Headers.TryGetValues(n, out v) ? v.FirstOrDefault()?.Trim() : null;
        return new SubscriptionResponse(text,
            H("content-disposition") is { } cd ? ParseFilename(cd) : null,
            H("subscription-userinfo") is { } ui ? SubscriptionUsage.Parse(ui) : null,
            int.TryParse(H("profile-update-interval"), out var h) && h > 0 ? h : null,
            H("profile-web-page-url") is { Length: > 0 } home ? home : null);
    }

    /// <summary>A profile must at least declare proxies or proxy providers; anything else is a web page or a share-link list.</summary>
    public static void Validate(string text)
    {
        var head = text[..Math.Min(4096, text.Length)].ToLowerInvariant();
        if (head.Contains("<html") || head.Contains("<!doctype")) throw new KiteException("The link did not return a Clash profile: it is a web page");
        if (ProxiesKey().IsMatch(text)) return;
        var compact = text.Trim();
        if (compact.Length > 32 && ShareList().IsMatch(compact)) throw new KiteException("The link did not return a Clash profile: it is a base64 share-link list; ask the provider for a Clash link");
        throw new KiteException("The link did not return a Clash profile: no proxies in it");
    }

    /// <summary><c>attachment; filename="a.yaml"</c> or <c>attachment;filename*=UTF-8''%E7%8B%97.yaml</c>.</summary>
    public static string? ParseFilename(string header)
    {
        string? name = null;
        foreach (var part in header.Split(';', StringSplitOptions.TrimEntries))
        {
            if (part.StartsWith("filename*=", StringComparison.OrdinalIgnoreCase))
            {
                var v = part["filename*=".Length..];
                var q = v.IndexOf("''", StringComparison.Ordinal);
                name = Uri.UnescapeDataString(q >= 0 ? v[(q + 2)..] : v);
                break;
            }
            if (part.StartsWith("filename=", StringComparison.OrdinalIgnoreCase)) name ??= Uri.UnescapeDataString(Utf8(part["filename=".Length..].Trim('"')));
        }
        name = name?.Trim();
        if (string.IsNullOrEmpty(name)) return null;
        foreach (var ext in new[] { ".yaml", ".yml", ".txt" })
            if (name.EndsWith(ext, StringComparison.OrdinalIgnoreCase)) name = name[..^ext.Length];
        return name.Length == 0 ? null : name;
    }

    /// <summary>.NET reads header bytes as Latin-1; some providers send raw UTF-8.</summary>
    private static string Utf8(string s)
    {
        if (s.All(c => c < 0x80) || s.Any(c => c > 0xFF)) return s;
        try { return new UTF8Encoding(false, true).GetString(Encoding.Latin1.GetBytes(s)); } catch (ArgumentException) { return s; }
    }

    [GeneratedRegex(@"^(proxies|proxy-providers|proxy-groups):", RegexOptions.Multiline)] private static partial Regex ProxiesKey();
    [GeneratedRegex(@"^[A-Za-z0-9+/=\s_-]+$")] private static partial Regex ShareList();
}
