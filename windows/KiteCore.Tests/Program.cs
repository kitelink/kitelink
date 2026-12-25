using System.Diagnostics;
using KiteCore;

// Usage: dotnet run                    unit checks
//        dotnet run -- live <profile>  also runs the real core (KITELINK_CORE) on a profile and drives the model
//        dotnet run -- check <data>    builds every profile in a data folder and has the core check it (names only printed)
var failed = 0;
void Eq<T>(string what, T got, T want) { var ok = EqualityComparer<T>.Default.Equals(got, want); if (!ok) failed++; Console.WriteLine($"{(ok ? "ok  " : "FAIL")} {what}{(ok ? "" : $": got <{got}>, want <{want}>")}"); }
void True(string what, bool ok) => Eq(what, ok, true);

foreach (var (raw, region) in new (string, string?)[] { ("🇯🇵 日本 IEPL 专线 1", "JP"), ("4台湾-专线(AnyTLS)", "TW"), ("JP-A", "JP"), ("12美国西雅图-优化(hy2)", "US"), ("Traffic: 52.34 GB | 400 GB", null), ("ID-A", "ID"), ("IN-A", "IN"), ("UK-A", "GB"), ("DIRECT", null), ("Expire: 2027-04-04", null) })
    Eq($"region of {raw}", NodeName.Parse(raw).Region, region);
Eq("title without flag", NodeName.Parse("🇯🇵 日本 IEPL 专线 1").Title, "日本 IEPL 专线 1");
Eq("title without bracketed flag", NodeName.Parse("[🇭🇰] 01").Title, "01");

var u = SubscriptionUsage.Parse("upload=1024; download=2147483648; total=107374182400; expire=1798761600")!;
Eq("usage download", u.Download, 2147483648);
Eq("usage total", u.Total, 107374182400);
Eq("filename*", Subscription.ParseFilename("attachment;filename*=UTF-8''%E9%A3%8E%E7%AD%9D%E7%BA%BF.com"), "风筝线.com");
Eq("filename", Subscription.ParseFilename("attachment; filename=\"Sky Atlas.yaml\""), "Sky Atlas");

var profile = """
port: 7890
mixed-port: 7893
external-controller: 0.0.0.0:9090
bind-address: '*'
tun: {enable: true, stack: gvisor}
proxies:
  - {name: "🇭🇰 a", type: ss, server: x, port: 1, cipher: aes-128-gcm, password: "0123"}
proxy-groups:
  - {name: Proxies, type: select, proxies: ["🇭🇰 a"]}
rules:
  - MATCH,Proxies
""";
var built = ConfigBuilder.Build(profile, "prepend-rules:\n  - DOMAIN-SUFFIX,example.com,DIRECT\ndns:\n  enable: true\n", "# only a comment\n", new CoreSettings { MixedPort = 7777 }, "s");
True("mixed port is ours", built.Contains("mixed-port: 7777"));
True("other listeners are gone", !built.Contains("port: 7890") && !built.Contains("bind-address"));
True("controller is local", built.Contains("external-controller: \"127.0.0.1:9090\""));
True("override rule comes first", built.IndexOf("DOMAIN-SUFFIX,example.com", StringComparison.Ordinal) is > 0 and var i1 && i1 < built.IndexOf("MATCH,Proxies", StringComparison.Ordinal));
True("quoted number stays a string", built.Contains("\"0123\""));
True("tun is off", built.Contains("tun: {enable: false, stack: gvisor}"));
True("store-selected", built.Contains("store-selected: true"));

var anchors = ConfigBuilder.Build("base: &a {x: 1}\nproxies: [{<<: *a, name: n}]\n", "dns: &a {enable: true}\nother: *a\n", null, new CoreSettings(), "s");
True("anchors are expanded, each from its own file", !anchors.Contains('&') && !anchors.Contains('*') && anchors.Contains("<<: {x: 1}") && anchors.Contains("other: {enable: true}"));

Eq("cidr /8", SystemProxy.WinInetBypass("10.0.0.0/8"), "10.*");
Eq("cidr /16", SystemProxy.WinInetBypass("192.168.0.0/16,<local>"), "192.168.*;<local>");
Eq("cidr /24", SystemProxy.WinInetBypass("192.168.8.0/24"), "192.168.8.*");
var twelve = SystemProxy.WinInetBypass("172.16.0.0/12").Split(';');
True("cidr /12", twelve is ["172.16.*", .., "172.31.*"] && twelve.Length == 16);
var tailnet = SystemProxy.WinInetBypass("100.64.0.0/10").Split(';');
True("cidr /10", tailnet is ["100.64.*", .., "100.127.*"] && tailnet.Length == 64);

var tmp = Directory.CreateTempSubdirectory("kitelink-test").FullName;
try
{
    var store = new Store(tmp);
    File.WriteAllText(store.SettingsFile, """{"activeProfileID":"x","showInDock":true,"tailscale":{"enabled":true},"core":{"mixedPort":7001}}""");
    var s = store.LoadSettings();
    Eq("settings: known key", s.Core.MixedPort, 7001);
    Eq("settings: missing key keeps its default", s.Core.UnifiedDelay, true);
    store.Save(s);
    True("settings: unknown keys survive", File.ReadAllText(store.SettingsFile) is var t && t.Contains("tailscale") && t.Contains("showInDock"));
    store.Save([new Profile { Id = "p", Name = "名", UpdatedAt = DateTimeOffset.FromUnixTimeSeconds(1700000000).AddMilliseconds(123) }]);
    True("dates have no fraction", File.ReadAllText(store.ProfilesFile).Contains("\"2023-11-14T22:13:20Z\""));

    var verge = Directory.CreateDirectory(Path.Combine(tmp, "verge")).FullName;
    Directory.CreateDirectory(Path.Combine(verge, "profiles"));
    File.WriteAllText(Path.Combine(verge, "profiles.yaml"), "current: a\nitems:\n- {uid: r, type: rules, file: r.yaml}\n- {uid: a, type: remote, name: A, file: a.yaml, url: 'https://x.test/s', selected: [{name: G, now: N}], option: {update_interval: 1440, rules: r}}\n- {uid: l, type: local, name: L, file: a.yaml}\n");
    File.WriteAllText(Path.Combine(verge, "profiles", "a.yaml"), profile);
    File.WriteAllText(Path.Combine(verge, "profiles", "r.yaml"), "prepend:\n  - 'DOMAIN,a.test,DIRECT'\nappend: []\ndelete: []\n");
    var items = VergeImport.Load(verge);
    Eq("verge: remote and local", items.Count, 2);
    True("verge: current, selection, interval", items[0] is { IsCurrent: true, UpdateIntervalHours: 24 } && items[0].Selections["G"] == "N");
    True("verge: rule edits become an override", items[0].Override.Contains("prepend-rules:") && items[0].Override.Contains("DOMAIN,a.test,DIRECT") && !items[0].Override.Contains("append"));
    True("verge: the override applies", ConfigBuilder.Build(profile, null, items[0].Override, new CoreSettings(), "s").Contains("DOMAIN,a.test,DIRECT"));
}
finally { Directory.Delete(tmp, true); }

if (args is ["check", var data])
{
    var store = new Store(data);
    foreach (var p in store.LoadProfiles())
    {
        var yaml = ConfigBuilder.Build(store.ProfileYaml(p.Id)!, store.Override(null), store.Override(p.Id), store.LoadSettings().Core, "check");
        var f = Path.Combine(store.CoreDirectory, "config.check.yaml");
        File.WriteAllText(f, yaml);
        Eq($"core accepts {p.Name}", await CoreProcess.Check(f, store.CoreDirectory), null);
        File.Delete(f);
    }
}
if (args is ["live", var sample])
{
    var dir = Directory.CreateTempSubdirectory("kitelink-live").FullName;
    var store = new Store(dir);
    foreach (var g in new[] { "geoip.metadb", "geosite.dat", "country.mmdb" })
        if (Path.Combine(Path.GetDirectoryName(CoreProcess.Binary)!, g) is var src && File.Exists(src)) File.Copy(src, Path.Combine(store.CoreDirectory, g));
    var set = store.LoadSettings(); set.Core.MixedPort = 17890; set.Core.ControllerPort = 19090; store.Save(set);
    var m = new AppModel(store);
    m.Notice += (text, error) => Console.WriteLine($"     notice: {text}");
    var before = OperatingSystem.IsWindows() ? SystemProxy.Read() : null;
    try
    {
        await m.AddFile(sample);
        Eq("core runs", m.State, CoreState.Running);
        Console.WriteLine($"     {m.StateLabel}{(m.State == CoreState.Failed ? ": " + m.StateDetail : "")}; {m.Groups.Count} groups");
        var g = m.CurrentGroup!;
        var node = g.All!.Last();
        await m.Select(g.Name, node);
        Eq("a pick sticks", m.CurrentGroup!.Now, node);
        Eq("a pick is saved", store.LoadProfiles()[0].Selections[g.Name], node);
        var sw = Stopwatch.StartNew();
        await m.TestGroup(g.Name);
        while (m.Testing.Count > 0 && sw.Elapsed.TotalSeconds < 30) await Task.Delay(100);
        Console.WriteLine($"     latency test {sw.Elapsed.TotalSeconds:F1}s: {string.Join(", ", m.Nodes(m.CurrentGroup!).Take(4).Select(n => $"{n.Name} {m.DelayOf(n)}"))}");
        using var http = new HttpClient(new SocketsHttpHandler { Proxy = new System.Net.WebProxy("127.0.0.1", 17890) }) { Timeout = TimeSpan.FromSeconds(15) };
        Eq("a request goes through the mixed port", (int)(await http.GetAsync("http://cp.cloudflare.com/generate_204")).StatusCode, 204);
        await m.SaveOverride(null, "prepend-rules:\n  - DOMAIN,blocked.test,REJECT\n");
        Eq("still running after an override", m.State, CoreState.Running);
        True("override is in the running config", File.ReadAllText(store.RuntimeConfig).Contains("blocked.test"));
        try { await m.SaveOverride(null, "rules:\n  - NOPE,x,y\n"); True("a bad override is refused", false); } catch (KiteException e) { True($"a bad override is refused ({e.Message})", !store.Override(null).Contains("NOPE")); }
        if (OperatingSystem.IsWindows())
        {
            await m.SetSystemProxy(true);
            True("system proxy points at us", SystemProxy.IsEnabled(17890));
            m.Settings.Core.MixedPort = 17891;
            await m.ApplyListeners();
            True("a port change moves the system proxy", SystemProxy.IsEnabled(17891));
            foreach (var p in Process.GetProcessesByName("mihomo")) if (p.MainModule?.FileName == CoreProcess.Binary) p.Kill();
            for (var i = 0; i < 50 && (m.State != CoreState.Failed || SystemProxy.IsEnabled(17891)); i++) await Task.Delay(100);
            Eq("a dead core is noticed", m.State, CoreState.Failed);
            Eq("a dead core takes the system proxy with it", SystemProxy.Read(), before);
            await m.Start();
            True("retry brings both back", m.State == CoreState.Running && SystemProxy.IsEnabled(17891));
            await m.SetSystemProxy(false);
            Eq("switching off restores what was there", SystemProxy.Read(), before);
            await m.SetSystemProxy(true);
            m.Shutdown();
            Eq("quitting restores what was there", SystemProxy.Read(), before);
        }
    }
    finally { m.Shutdown(); Directory.Delete(dir, true); }
}
Console.WriteLine(failed == 0 ? "ALL OK" : $"{failed} FAILED");
return failed == 0 ? 0 : 1;
