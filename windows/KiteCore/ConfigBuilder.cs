using YamlDotNet.Core;
using YamlDotNet.RepresentationModel;

namespace KiteCore;

/// <summary>
/// Turns a profile into the config the core runs: profile YAML, then the global override, then the profile's own
/// override, then the keys the app owns. Overrides use the Clash Verge "Merge" convention: a top-level key replaces the
/// profile's; prepend-/append- rules, proxies and proxy-groups splice into those lists. Works on YAML nodes so quoting
/// and key order survive.
/// </summary>
public static class ConfigBuilder
{
    private static readonly (string Key, string List, bool Prepend)[] Splices =
    [
        ("prepend-rules", "rules", true), ("append-rules", "rules", false),
        ("prepend-proxies", "proxies", true), ("append-proxies", "proxies", false),
        ("prepend-proxy-groups", "proxy-groups", true), ("append-proxy-groups", "proxy-groups", false),
    ];

    private static readonly string[] Dropped =
    [
        "port", "socks-port", "redir-port", "tproxy-port", "external-controller-unix", "external-controller-pipe",
        "external-controller-cors", "external-ui", "external-ui-url", "external-ui-name", "external-controller-tls", "secret",
    ];

    public static string Build(string profile, string? globalOverride, string? profileOverride, CoreSettings core, string secret)
    {
        var root = Parse(profile, "profile");
        if (!string.IsNullOrWhiteSpace(globalOverride)) Apply(Parse(globalOverride, "global override"), root);
        if (!string.IsNullOrWhiteSpace(profileOverride)) Apply(Parse(profileOverride, "profile override"), root);
        Force(core, secret, root);
        using var w = new StringWriter { NewLine = "\n" };
        new YamlStream(new YamlDocument(root)).Save(w, false);
        return w.ToString();
    }

    /// <summary>Only checks that an override parses as a YAML mapping.</summary>
    public static void Check(string text) { if (!string.IsNullOrWhiteSpace(text)) Parse(text, "override"); }

    private static YamlMappingNode Parse(string text, string what)
    {
        var s = new YamlStream();
        try { s.Load(new StringReader(text.TrimStart('\uFEFF'))); }
        catch (YamlException e) { throw new KiteException($"Cannot read the {what}: line {e.Start.Line}: {e.Message}"); }
        if (s.Documents.Count == 0) return [];
        // A file with only comments is one empty scalar.
        if (s.Documents[0].RootNode is YamlScalarNode { Value: null or "" }) return [];
        // Aliases are written out in full: the profile's and the override's anchors may share names.
        foreach (var n in s.Documents[0].AllNodes) n.Anchor = AnchorName.Empty;
        return s.Documents[0].RootNode as YamlMappingNode ?? throw new KiteException($"Cannot read the {what}: the top level must be a mapping");
    }

    private static void Apply(YamlMappingNode over, YamlMappingNode root)
    {
        foreach (var (k, v) in over.Children)
        {
            if (k is not YamlScalarNode { Value: { } key }) continue;
            var splice = Splices.FirstOrDefault(s => s.Key == key);
            if (splice.Key == null) { Set(root, key, v); continue; }
            if (v is not YamlSequenceNode items) continue;
            var old = root.Children.TryGetValue(splice.List, out var l) && l is YamlSequenceNode seq ? seq.Children : [];
            var merged = new YamlSequenceNode(splice.Prepend ? items.Children.Concat(old) : old.Concat(items.Children));
            Set(root, splice.List, merged);
        }
    }

    /// <summary>Keys the app decides. The profile's listeners go away so only the mixed port is open.</summary>
    private static void Force(CoreSettings core, string secret, YamlMappingNode root)
    {
        foreach (var k in Dropped) root.Children.Remove(k);
        Set(root, "mixed-port", Plain(core.MixedPort.ToString()));
        Set(root, "allow-lan", Bool(core.AllowLan));
        if (core.AllowLan) Set(root, "bind-address", Quoted("*")); else root.Children.Remove("bind-address");
        Set(root, "mode", Plain(core.Mode));
        Set(root, "log-level", Plain(core.LogLevel));
        Set(root, "ipv6", Bool(core.Ipv6));
        Set(root, "unified-delay", Bool(core.UnifiedDelay));
        Set(root, "tcp-concurrent", Bool(core.TcpConcurrent));
        Set(root, "external-controller", Quoted($"127.0.0.1:{core.ControllerPort}"));
        Set(root, "secret", Quoted(secret));
        // Selections are replayed by the app and remembered by the core across restarts.
        var profile = root.Children.TryGetValue("profile", out var p) && p is YamlMappingNode pm ? pm : [];
        Set(profile, "store-selected", Bool(true));
        Set(root, "profile", profile);
        // TUN needs a privileged helper, which this version does not ship.
        if (root.Children.TryGetValue("tun", out var t) && t is YamlMappingNode tun) Set(tun, "enable", Bool(false));
    }

    private static void Set(YamlMappingNode m, string key, YamlNode value) => m.Children[new YamlScalarNode(key)] = value;
    private static YamlScalarNode Plain(string s) => new(s) { Style = ScalarStyle.Plain };
    private static YamlScalarNode Quoted(string s) => new(s) { Style = ScalarStyle.DoubleQuoted };
    private static YamlScalarNode Bool(bool b) => Plain(b ? "true" : "false");
}

/// <summary>An error whose message is meant for the user.</summary>
public class KiteException(string message) : Exception(message);
