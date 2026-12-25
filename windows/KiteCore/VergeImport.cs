using YamlDotNet.RepresentationModel;

namespace KiteCore;

/// <summary>Reads Clash Verge Rev's profile list so its subscriptions, node choices and rule edits come over offline.</summary>
public static class VergeImport
{
    public sealed record Item(string Id, string Name, string? Url, string? File, Dictionary<string, string> Selections,
        SubscriptionUsage? Usage, string? HomeUrl, int? UpdateIntervalHours, DateTimeOffset? UpdatedAt, bool IsCurrent, string Override);

    public static string DefaultDirectory => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "io.github.clash-verge-rev.clash-verge-rev");

    public static bool IsInstalled(string? dir = null) => File.Exists(Path.Combine(dir ?? DefaultDirectory, "profiles.yaml"));

    public static List<Item> Load(string? dir = null)
    {
        dir ??= DefaultDirectory;
        if (ReadYaml(Path.Combine(dir, "profiles.yaml")) is not YamlMappingNode root || Get(root, "items") is not YamlSequenceNode items) return [];
        var files = items.OfType<YamlMappingNode>().Where(i => Str(i, "uid") != null).ToDictionary(i => Str(i, "uid")!, i => Str(i, "file"));
        string? PathOf(string? file) => file != null && File.Exists(Path.Combine(dir, "profiles", file)) ? Path.Combine(dir, "profiles", file) : null;
        var current = Str(root, "current");
        var result = new List<Item>();
        foreach (var it in items.OfType<YamlMappingNode>())
        {
            if (Str(it, "type") is not ("remote" or "local") || Str(it, "uid") is not { } uid) continue;
            var selections = new Dictionary<string, string>();
            if (Get(it, "selected") is YamlSequenceNode sel)
                foreach (var s in sel.OfType<YamlMappingNode>())
                    if (Str(s, "name") is { } g && Str(s, "now") is { } n) selections[g] = n;
            SubscriptionUsage? usage = null;
            if (Get(it, "extra") is YamlMappingNode x)
                usage = new SubscriptionUsage { Upload = Num(x, "upload") ?? 0, Download = Num(x, "download") ?? 0, Total = Num(x, "total"), Expire = Num(x, "expire") is > 0 and { } e ? DateTimeOffset.FromUnixTimeSeconds(e) : null };
            var opt = Get(it, "option") as YamlMappingNode;
            var minutes = opt != null ? Num(opt, "update_interval") : null;
            var edits = new List<string>();
            if (opt != null)
                foreach (var (key, list) in new[] { ("rules", "rules"), ("proxies", "proxies"), ("groups", "proxy-groups") })
                    if (Str(opt, key) is { } id && files.TryGetValue(id, out var f) && PathOf(f) is { } path) edits.AddRange(Edits(path, list));
            result.Add(new Item(uid, Str(it, "name") ?? "Imported", Str(it, "url") is { Length: > 0 } url ? url : null, PathOf(Str(it, "file")), selections, usage,
                Str(it, "home"), minutes is > 0 ? Math.Max(1, (int)(minutes.Value / 60)) : null,
                Num(it, "updated") is { } t ? DateTimeOffset.FromUnixTimeSeconds(t) : null, uid == current, string.Concat(edits)));
        }
        return result;
    }

    /// <summary>Verge keeps rule, proxy and group edits as prepend / append lists; the same thing in override keys.</summary>
    private static IEnumerable<string> Edits(string file, string list)
    {
        if (ReadYaml(file) is not YamlMappingNode m) yield break;
        foreach (var side in new[] { "prepend", "append" })
        {
            if (Get(m, side) is not YamlSequenceNode { Children.Count: > 0 } s) continue;
            using var w = new StringWriter { NewLine = "\n" };
            new YamlStream(new YamlDocument(new YamlMappingNode(new YamlScalarNode($"{side}-{list}"), s))).Save(w, false);
            yield return w.ToString().Replace("...\n", "");
        }
    }

    private static YamlNode? ReadYaml(string f)
    {
        var s = new YamlStream();
        using var r = new StreamReader(f);
        s.Load(r);
        return s.Documents.Count > 0 ? s.Documents[0].RootNode : null;
    }
    private static YamlNode? Get(YamlMappingNode m, string k) => m.Children.TryGetValue(k, out var v) ? v : null;
    private static string? Str(YamlMappingNode m, string k) => Get(m, k) is YamlScalarNode { Value: { } v } && v is not ("null" or "~") ? v : null;
    private static long? Num(YamlMappingNode m, string k) => long.TryParse(Str(m, k), out var n) ? n : null;
}
