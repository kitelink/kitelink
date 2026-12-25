using System.Net;
using System.Net.Http.Json;
using System.Net.WebSockets;
using System.Runtime.CompilerServices;
using System.Text;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace KiteCore;

/// <summary>A proxy or group as the core reports it.</summary>
public sealed class ProxyInfo
{
    [JsonPropertyName("name")] public string Name { get; set; } = "";
    [JsonPropertyName("type")] public string Type { get; set; } = "";
    /// <summary>For groups: the node currently in use.</summary>
    [JsonPropertyName("now")] public string? Now { get; set; }
    /// <summary>For groups: members in config order.</summary>
    [JsonPropertyName("all")] public List<string>? All { get; set; }
    [JsonPropertyName("history")] public List<DelayPoint>? History { get; set; }
    [JsonPropertyName("hidden")] public bool? Hidden { get; set; }
    [JsonPropertyName("fixed")] public string? Fixed { get; set; }

    public sealed class DelayPoint { [JsonPropertyName("delay")] public int Delay { get; set; } }

    [JsonIgnore] public bool IsGroup => All != null;
    [JsonIgnore] public int? LastDelay => History is { Count: > 0 } h ? h[^1].Delay : null;
    [JsonIgnore] public bool IsAutomatic => Type is "URLTest" or "Fallback" or "LoadBalance";
    [JsonIgnore] public bool IsFixed => !string.IsNullOrEmpty(Fixed);
    [JsonIgnore] public bool IsBuiltin => Type is "Direct" or "Reject" or "RejectDrop" or "Compatible" or "Pass";

    /// <summary>Short protocol label for a node.</summary>
    [JsonIgnore] public string TypeLabel => Type switch
    {
        "Shadowsocks" => "ss", "ShadowsocksR" => "ssr", "Hysteria" => "hy", "Hysteria2" => "hy2", "WireGuard" => "wg",
        "Socks5" => "socks", "RejectDrop" => "reject", "Selector" => "select", "URLTest" => "auto", "LoadBalance" => "balance",
        _ => Type.ToLowerInvariant(),
    };
}

public sealed class ConnectionInfo
{
    [JsonPropertyName("id")] public string Id { get; set; } = "";
    [JsonPropertyName("upload")] public long Upload { get; set; }
    [JsonPropertyName("download")] public long Download { get; set; }
    [JsonPropertyName("start")] public string Start { get; set; } = "";
    [JsonPropertyName("chains")] public List<string> Chains { get; set; } = [];
    [JsonPropertyName("rule")] public string Rule { get; set; } = "";
    [JsonPropertyName("rulePayload")] public string RulePayload { get; set; } = "";
    [JsonPropertyName("metadata")] public Meta Metadata { get; set; } = new();

    public sealed class Meta
    {
        [JsonPropertyName("host")] public string Host { get; set; } = "";
        [JsonPropertyName("destinationIP")] public string DestinationIp { get; set; } = "";
        [JsonPropertyName("destinationPort")] public string DestinationPort { get; set; } = "";
        [JsonPropertyName("process")] public string? Process { get; set; }
    }

    [JsonIgnore] public string Target => $"{(Metadata.Host.Length > 0 ? Metadata.Host : Metadata.DestinationIp)}:{Metadata.DestinationPort}";
}

public sealed class ConnectionsSnapshot
{
    [JsonPropertyName("downloadTotal")] public long DownloadTotal { get; set; }
    [JsonPropertyName("uploadTotal")] public long UploadTotal { get; set; }
    [JsonPropertyName("connections")] public List<ConnectionInfo>? Connections { get; set; }
}

public sealed record Traffic([property: JsonPropertyName("up")] long Up, [property: JsonPropertyName("down")] long Down);
public sealed record LogLine([property: JsonPropertyName("type")] string Type, [property: JsonPropertyName("payload")] string Payload);

/// <summary>The mihomo external controller (REST + websocket streams). One instance per running core.</summary>
public sealed class ClashApi : IDisposable
{
    private readonly HttpClient _http;
    private readonly int _port;
    private readonly string _secret;

    public ClashApi(int port, string secret)
    {
        _port = port;
        _secret = secret;
        // Never through the proxy we are controlling.
        _http = new HttpClient(new SocketsHttpHandler { UseProxy = false }) { BaseAddress = new Uri($"http://127.0.0.1:{port}"), Timeout = Timeout.InfiniteTimeSpan };
        _http.DefaultRequestHeaders.Authorization = new("Bearer", secret);
    }

    public void Dispose() => _http.Dispose();

    private async Task<HttpResponseMessage> Send(HttpMethod method, string path, object? body = null, int timeoutMs = 30_000)
    {
        using var cts = new CancellationTokenSource(timeoutMs);
        using var req = new HttpRequestMessage(method, path);
        if (body != null) req.Content = JsonContent.Create(body);
        HttpResponseMessage r;
        try { r = await _http.SendAsync(req, cts.Token); }
        catch (HttpRequestException) { throw new KiteException("The core is not running."); }
        catch (OperationCanceledException) { throw new KiteException("The core did not answer in time."); }
        if ((int)r.StatusCode < 400) return r;
        var text = await r.Content.ReadAsStringAsync();
        try { text = JsonDocument.Parse(text).RootElement.GetProperty("message").GetString() ?? text; } catch (Exception) { /* not JSON */ }
        throw new KiteException(text.Length == 0 ? $"HTTP {(int)r.StatusCode}" : text);
    }

    private async Task<T> Get<T>(string path, int timeoutMs = 30_000)
    {
        using var r = await Send(HttpMethod.Get, path, null, timeoutMs);
        return await r.Content.ReadFromJsonAsync<T>() ?? throw new KiteException("Unexpected reply from the core.");
    }

    private sealed record VersionReply([property: JsonPropertyName("version")] string Version);
    private sealed record ProxiesReply([property: JsonPropertyName("proxies")] Dictionary<string, ProxyInfo> Proxies);

    public async Task<string> Version(int timeoutMs = 2000) => (await Get<VersionReply>("/version", timeoutMs)).Version;
    public async Task<Dictionary<string, ProxyInfo>> Proxies() => (await Get<ProxiesReply>("/proxies")).Proxies;

    /// <summary>Groups in config order. mihomo's GLOBAL group lists groups before nodes in config order.</summary>
    public static List<ProxyInfo> OrderedGroups(Dictionary<string, ProxyInfo> all)
    {
        if (!all.TryGetValue("GLOBAL", out var global) || global.All == null)
            return [.. all.Values.Where(p => p.IsGroup && p.Name != "GLOBAL").OrderBy(p => p.Name, StringComparer.Ordinal)];
        return [.. global.All.Select(n => all.GetValueOrDefault(n)).Where(p => p is { IsGroup: true, Hidden: not true }).Select(p => p!)];
    }

    public async Task Select(string group, string node) => (await Send(HttpMethod.Put, $"/proxies/{Uri.EscapeDataString(group)}", new { name = node })).Dispose();
    /// <summary>Lets an automatic group pick again after a manual selection fixed it.</summary>
    public async Task Unfix(string group) => (await Send(HttpMethod.Delete, $"/proxies/{Uri.EscapeDataString(group)}")).Dispose();
    public async Task TestNode(string node, string url, int timeoutMs) =>
        (await Send(HttpMethod.Get, $"/proxies/{Uri.EscapeDataString(node)}/delay?url={Uri.EscapeDataString(url)}&timeout={timeoutMs}", null, timeoutMs + 5000)).Dispose();
    public async Task TestGroup(string group, string url, int timeoutMs) =>
        (await Send(HttpMethod.Get, $"/group/{Uri.EscapeDataString(group)}/delay?url={Uri.EscapeDataString(url)}&timeout={timeoutMs}", null, timeoutMs * 3 + 10_000)).Dispose();
    public async Task SetMode(string mode) => (await Send(HttpMethod.Patch, "/configs", new { mode })).Dispose();
    /// <summary>Reloads the config file without restarting the process.</summary>
    public async Task Reload(string path) => (await Send(HttpMethod.Put, "/configs?force=true", new { path }, 60_000)).Dispose();
    public async Task UpdateGeo() => (await Send(HttpMethod.Post, "/configs/geo", null, 180_000)).Dispose();
    public async Task CloseAllConnections() => (await Send(HttpMethod.Delete, "/connections")).Dispose();

    public IAsyncEnumerable<Traffic> TrafficStream(CancellationToken ct) => Stream<Traffic>("/traffic", ct);
    public IAsyncEnumerable<LogLine> LogStream(string level, CancellationToken ct) => Stream<LogLine>($"/logs?level={level}", ct);
    public IAsyncEnumerable<ConnectionsSnapshot> ConnectionStream(CancellationToken ct) => Stream<ConnectionsSnapshot>("/connections", ct);

    /// <summary>Decoded websocket messages until cancelled or the core goes away.</summary>
    private async IAsyncEnumerable<T> Stream<T>(string path, [EnumeratorCancellation] CancellationToken ct)
    {
        using var ws = new ClientWebSocket();
        ws.Options.Proxy = null;
        ws.Options.SetRequestHeader("Authorization", $"Bearer {_secret}");
        await ws.ConnectAsync(new Uri($"ws://127.0.0.1:{_port}{path}"), ct);
        var buf = new byte[32 * 1024];
        using var ms = new MemoryStream();
        while (ws.State == WebSocketState.Open)
        {
            ms.SetLength(0);
            WebSocketReceiveResult r;
            do
            {
                r = await ws.ReceiveAsync(buf, ct);
                if (r.MessageType == WebSocketMessageType.Close) yield break;
                ms.Write(buf, 0, r.Count);
            } while (!r.EndOfMessage);
            T? v = default;
            try { v = JsonSerializer.Deserialize<T>(ms.GetBuffer().AsSpan(0, (int)ms.Length)); } catch (JsonException) { }
            if (v != null) yield return v;
        }
    }
}
