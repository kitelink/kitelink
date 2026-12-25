using System.Security.Cryptography;
using System.Text.RegularExpressions;

namespace KiteCore;

public enum CoreState { Stopped, Starting, Running, Failed }

/// <summary>
/// Everything the window and the tray show, and every action they take. Lives on one thread (the UI's); awaits come back
/// to it. Views listen to <see cref="Changed"/>.
/// </summary>
public sealed partial class AppModel
{
    public Store Store { get; }
    public AppSettings Settings { get; }
    public List<Profile> Profiles { get; }
    public CoreState State { get; private set; } = CoreState.Stopped;
    /// <summary>The core's version while running, the reason after a failure.</summary>
    public string StateDetail { get; private set; } = "";
    public Dictionary<string, ProxyInfo> Proxies { get; private set; } = [];
    public List<ProxyInfo> Groups { get; private set; } = [];
    public Traffic Traffic { get; private set; } = new(0, 0);
    public HashSet<string> Testing { get; } = [];
    public HashSet<string> Updating { get; } = [];
    public ClashApi? Api { get; private set; }

    [Flags] public enum What { State = 1, Proxies = 2, Traffic = 4, Profiles = 8, Settings = 16 }
    public event Action<What>? Changed;
    /// <summary>A short message for the user; true when it is an error.</summary>
    public event Action<string, bool>? Notice;

    private readonly CoreProcess _core = new();
    private readonly SemaphoreSlim _gate = new(1, 1);
    private readonly string _secret = Convert.ToHexStringLower(RandomNumberGenerator.GetBytes(16));
    private readonly HashSet<string> _autoTested = [];
    private readonly Dictionary<string, DateTimeOffset> _failedAt = [];
    private readonly SynchronizationContext? _ui = SynchronizationContext.Current;
    private CancellationTokenSource? _traffic;
    private string? _selectedGroup;

    public AppModel(Store? store = null)
    {
        Store = store ?? new Store();
        Settings = Store.LoadSettings();
        Profiles = Store.LoadProfiles();
        _core.Exited += code => { if (_ui != null) _ui.Post(_ => CoreExited(code), null); else CoreExited(code); };
    }

    private void Raise(What w) => Changed?.Invoke(w);
    public void Notify(string text, bool error = false) => Notice?.Invoke(text, error);

    public Profile? ActiveProfile => Profiles.Find(p => p.Id == Settings.ActiveProfileId);
    public ProxyInfo? CurrentGroup => Groups.Find(g => g.Name == _selectedGroup) ?? Groups.FirstOrDefault();
    public string StateLabel => State switch { CoreState.Stopped => "Stopped", CoreState.Starting => "Starting…", CoreState.Running => $"mihomo {StateDetail}", _ => "Failed" };
    /// <summary>What the tray says in one line.</summary>
    public string StatusLine => State == CoreState.Running && Groups.FirstOrDefault()?.Now is { } now ? NodeName.Parse(now).Display : StateLabel;

    public void SaveSettings() { Store.Save(Settings); Raise(What.Settings); }
    private void SaveProfiles() { Store.Save(Profiles); Raise(What.Profiles); }
    private void Set(CoreState s, string detail = "") { State = s; StateDetail = detail; Raise(What.State); }

    // ---- lifecycle

    public async Task Boot()
    {
        InstallGeo();
        if (ActiveProfile == null && Profiles.Count > 0) { Settings.ActiveProfileId = Profiles[0].Id; SaveSettings(); }
        // A run that was killed with System Proxy on left Windows pointing at us; reconcile settles it either way.
        if (OperatingSystem.IsWindows() && File.Exists(Store.ProxyBackup)) _appliedPort = Settings.Core.MixedPort;
        if (ActiveProfile != null && Settings.StartProxyOnLaunch) await Start(); else await ReconcileSystemProxy();
    }

    /// <summary>On quit and at logoff: Windows gets its own proxy settings back, then the core stops.</summary>
    public void Shutdown()
    {
        if (OperatingSystem.IsWindows() && (_appliedPort != null || File.Exists(Store.ProxyBackup))) SystemProxy.Disable(Store.ProxyBackup, _appliedPort ?? Settings.Core.MixedPort);
        _appliedPort = null;
        _traffic?.Cancel();
        _core.Stop();
    }

    /// <summary>Geo databases ship with the app; the core wants them next to its config.</summary>
    private void InstallGeo()
    {
        foreach (var f in new[] { "geoip.metadb", "geosite.dat", "country.mmdb" })
        {
            var src = Path.Combine(AppContext.BaseDirectory, "core", f);
            var dst = Path.Combine(Store.CoreDirectory, f);
            if (File.Exists(src) && !File.Exists(dst)) File.Copy(src, dst);
        }
    }

    // ---- system proxy

    /// <summary>The port Windows points at because of us, or null.</summary>
    private int? _appliedPort;
    private bool _reconciling;
    /// <summary>The mixed port did not bind, so pointing Windows at it would cut the machine off.</summary>
    private bool _listenerFailed;

    private int? WantedPort => Settings.SystemProxy && State == CoreState.Running && !_listenerFailed ? Settings.Core.MixedPort : null;

    /// <summary>The only place the system proxy changes while running: moves Windows to what the switch and the core ask for.</summary>
    private async Task ReconcileSystemProxy()
    {
        if (_reconciling || !OperatingSystem.IsWindows()) return;
        _reconciling = true;
        try
        {
            while (_appliedPort != WantedPort)
            {
                var want = WantedPort;
                var applied = _appliedPort ?? Settings.Core.MixedPort;
                await Task.Run(() =>
                {
                    // A port change restores first, so "before" is never our own old port.
                    if (want == null || File.Exists(Store.ProxyBackup) && want != applied) SystemProxy.Disable(Store.ProxyBackup, applied);
                    if (want is { } port) SystemProxy.Enable(port, Settings.Bypass, Store.ProxyBackup);
                });
                _appliedPort = want;
            }
        }
        catch (KiteException e) { Settings.SystemProxy = false; SaveSettings(); Notify(e.Message, true); }
        finally { _reconciling = false; }
        Raise(What.State);
    }

    public async Task SetSystemProxy(bool on)
    {
        Settings.SystemProxy = on;
        SaveSettings();
        if (on && State is CoreState.Stopped or CoreState.Failed && ActiveProfile != null) await Start(); else await ReconcileSystemProxy();
    }

    /// <summary>Applies an edited bypass list at once when the proxy is on.</summary>
    public async Task SetBypass(string bypass)
    {
        Settings.Bypass = bypass;
        SaveSettings();
        if (_appliedPort is { } port) await Task.Run(() => SystemProxy.Enable(port, bypass, Store.ProxyBackup));
    }

    // ---- core

    private async Task Gated(Func<Task> work) { await _gate.WaitAsync(); try { await work(); } finally { _gate.Release(); } }

    public Task Start() => Gated(StartCore);
    public Task Restart() => Gated(async () => { StopCore(); await StartCore(); });
    /// <summary>Stop asked for by the user: the switch goes off with it, so the window never claims a proxy that is not there.</summary>
    public Task UserStop() => Gated(async () =>
    {
        if (Settings.SystemProxy) { Settings.SystemProxy = false; SaveSettings(); }
        StopCore();
        await ReconcileSystemProxy();
    });

    private void StopCore()
    {
        _traffic?.Cancel();
        _core.Stop();
        Api?.Dispose();
        Api = null;
        Proxies = [];
        Groups = [];
        Traffic = new(0, 0);
        _autoTested.Clear();
        Set(CoreState.Stopped);
        Raise(What.Proxies | What.Traffic);
    }

    private async Task StartCore()
    {
        if (ActiveProfile is not { } profile) return;
        StopCore();
        Set(CoreState.Starting);
        try
        {
            WriteRuntimeConfig(profile);
            _core.Start(Store.CoreDirectory, Store.RuntimeConfig, Store.CoreLog);
            var api = new ClashApi(Settings.Core.ControllerPort, _secret);
            Api = api;
            string? version = null;
            for (var i = 0; i < 80 && version == null && _core.IsRunning && !_core.Errors.Any(e => e.Contains("External controller listen")); i++)
            {
                await Task.Delay(150);
                try { version = await api.Version(); } catch (KiteException) { }
            }
            if (version == null)
            {
                var why = _core.Errors.FirstOrDefault() ?? _core.LastLine;
                StopCore();
                throw new KiteException(why.Length > 0 ? Explain(why) : "The core did not start.");
            }
            Set(CoreState.Running, version);
            await ReplaySelections(profile);
            await RefreshProxies();
            _ = StreamTraffic(api);
            // The core keeps running when a listener cannot bind; without the mixed port nothing can use it.
            var bind = _core.Errors.Find(e => e.Contains("Mixed") && e.Contains("listen"));
            _listenerFailed = bind != null;
            if (bind != null) Notify(Explain(bind), true);
        }
        catch (Exception e) when (e is KiteException or IOException or System.ComponentModel.Win32Exception) { Set(CoreState.Failed, e.Message); }
        await ReconcileSystemProxy();
    }

    private async void CoreExited(int code)
    {
        if (State is not (CoreState.Running or CoreState.Starting) || _core.IsRunning) return;
        var last = _core.LastLine;
        if (State == CoreState.Starting) return;  // StartCore is watching and reports it
        StopCore();
        Set(CoreState.Failed, $"The core exited ({code}). {last}");
        // Do not leave Windows pointing at a port nobody listens on.
        await ReconcileSystemProxy();
    }

    /// <summary>Turns the core's bind error into what to do about it.</summary>
    private static string Explain(string s)
    {
        var port = BindPort().Match(s) is { Success: true } m ? m.Groups[1].Value : null;
        if (port == null) return s;
        if (s.Contains("Only one usage") || s.Contains("address already in use")) return $"Port {port} is in use by another app. Quit it, or change the port in Settings.";
        if (s.Contains("forbidden by its access permissions")) return $"Windows has reserved port {port}. Change the port in Settings.";
        return s;
    }
    [GeneratedRegex(@":(\d+): bind")] private static partial Regex BindPort();

    private void WriteRuntimeConfig(Profile profile)
    {
        var yaml = Store.ProfileYaml(profile.Id) ?? throw new KiteException("The profile file is missing; update the profile.");
        Store.WriteAtomic(Store.RuntimeConfig, ConfigBuilder.Build(yaml, Store.Override(null), Store.Override(profile.Id), Settings.Core, _secret));
    }

    /// <summary>Rebuilds the runtime config and hot-reloads it (or starts the core if it is not running).</summary>
    public async Task Reload()
    {
        if (ActiveProfile == null) { await UserStop(); return; }
        await Gated(async () =>
        {
            if (Api == null || State != CoreState.Running) { await StartCore(); return; }
            try
            {
                var profile = ActiveProfile!;
                WriteRuntimeConfig(profile);
                if (await CoreProcess.Check(Store.RuntimeConfig, Store.CoreDirectory) is { } why) throw new KiteException(why);
                await Api.Reload(Store.RuntimeConfig);
                _autoTested.Clear();
                await ReplaySelections(profile);
                await RefreshProxies();
            }
            catch (KiteException e) { Notify($"Reload failed: {e.Message}", true); }
        });
    }

    /// <summary>Settings that change listeners need a fresh process.</summary>
    public async Task ApplyListeners() { SaveSettings(); if (State is CoreState.Running or CoreState.Failed) await Restart(); }

    // ---- proxies

    public string? SelectedGroup { get => _selectedGroup; set { _selectedGroup = value; Raise(What.Proxies); AutoTest(); } }

    public async Task RefreshProxies()
    {
        if (Api is not { } api) return;
        try
        {
            var all = await api.Proxies();
            if (!ReferenceEquals(api, Api)) return;
            Proxies = all;
            Groups = ClashApi.OrderedGroups(all);
            Raise(What.Proxies);
            AutoTest();
        }
        catch (KiteException) { }
    }

    /// <summary>Latency to show: a node's own, or for a group the node it currently resolves to.</summary>
    public int? DelayOf(ProxyInfo p)
    {
        for (var hops = 0; p.IsGroup && hops < 8 && p.Now != null && Proxies.TryGetValue(p.Now, out var next); hops++) p = next;
        return p.IsGroup ? null : p.LastDelay;
    }

    public IEnumerable<ProxyInfo> Nodes(ProxyInfo g) => (g.All ?? []).Select(n => Proxies.GetValueOrDefault(n)).Where(p => p != null).Select(p => p!);

    /// <summary>The first time a group is shown with no latency on any node, test it, so the list is never a column of dashes.</summary>
    private void AutoTest()
    {
        if (State != CoreState.Running || CurrentGroup is not { } g || _autoTested.Contains(g.Name)) return;
        var nodes = Nodes(g).Where(n => !n.IsBuiltin).ToList();
        if (nodes.Count == 0 || nodes.Any(n => n.LastDelay != null)) return;
        _autoTested.Add(g.Name);
        _ = TestGroup(g.Name);
    }

    private async Task ReplaySelections(Profile profile)
    {
        foreach (var (g, n) in profile.Selections.ToList())
            try { if (Api != null) await Api.Select(g, n); } catch (KiteException) { /* the provider dropped that group or node */ }
    }

    public async Task Select(string group, string node)
    {
        if (Api == null) return;
        try
        {
            await Api.Select(group, node);
            if (ActiveProfile is { } p) { p.Selections[group] = node; SaveProfiles(); }
        }
        catch (KiteException e) { Notify(e.Message, true); }
        await RefreshProxies();
    }

    public async Task Unfix(string group)
    {
        try { if (Api != null) await Api.Unfix(group); } catch (KiteException) { }
        if (ActiveProfile?.Selections.Remove(group) == true) SaveProfiles();
        await RefreshProxies();
    }

    public Task TestGroup(string group) => Test(group, a => a.TestGroup(group, Settings.Core.LatencyUrl, Settings.Core.LatencyTimeoutMs));
    public Task TestNode(string node) => Test(node, a => a.TestNode(node, Settings.Core.LatencyUrl, Settings.Core.LatencyTimeoutMs));

    private async Task Test(string name, Func<ClashApi, Task> run)
    {
        if (Api == null || !Testing.Add(name)) return;
        Raise(What.Proxies);
        try { await run(Api); } catch (KiteException) { /* a timeout shows as one */ }
        finally { Testing.Remove(name); }
        Raise(What.Proxies);
        await RefreshProxies();
    }

    public async Task SetMode(string mode)
    {
        Settings.Core.Mode = mode;
        SaveSettings();
        try { if (Api != null) await Api.SetMode(mode); } catch (KiteException e) { Notify(e.Message, true); }
    }

    private async Task StreamTraffic(ClashApi api)
    {
        _traffic?.Cancel();
        var cts = _traffic = new CancellationTokenSource();
        try { await foreach (var t in api.TrafficStream(cts.Token)) { if (cts.IsCancellationRequested) return; if (t != Traffic) { Traffic = t; Raise(What.Traffic); } } }
        catch (Exception) { /* the core went away; CoreExited says so */ }
    }

    // ---- profiles

    public async Task<Profile> AddSubscription(string url, string? name = null)
    {
        url = url.Trim();
        var r = await Subscription.Fetch(url, Settings.EffectiveUserAgent);
        var p = new Profile
        {
            Name = !string.IsNullOrWhiteSpace(name) ? name.Trim() : r.Name ?? new Uri(url).Host, Url = url, AutoUpdate = true,
            Usage = r.Usage, UpdateIntervalHours = r.UpdateIntervalHours ?? 24, HomeUrl = r.HomeUrl, UpdatedAt = DateTimeOffset.UtcNow,
        };
        await Add(p, r.Text);
        return p;
    }

    public async Task AddFile(string path)
    {
        var text = await File.ReadAllTextAsync(path);
        Subscription.Validate(text);
        await Add(new Profile { Name = Path.GetFileNameWithoutExtension(path), UpdatedAt = DateTimeOffset.UtcNow }, text);
    }

    private async Task Add(Profile p, string yaml)
    {
        Store.WriteProfileYaml(p.Id, yaml);
        Profiles.Add(p);
        SaveProfiles();
        if (ActiveProfile == null) await Activate(p.Id);
    }

    public async Task ImportFromVerge(IEnumerable<VergeImport.Item> items)
    {
        var added = 0;
        string? current = null;
        foreach (var it in items.Where(i => i.Url == null || Profiles.All(p => p.Url != i.Url)))
        {
            var p = new Profile
            {
                Name = it.Name, Url = it.Url, AutoUpdate = it.Url != null, Selections = it.Selections, Usage = it.Usage, HomeUrl = it.HomeUrl,
                UpdateIntervalHours = it.Url != null ? it.UpdateIntervalHours ?? 24 : null, UpdatedAt = it.UpdatedAt,
            };
            try
            {
                // Verge's cached file first: it works even when the provider no longer answers.
                var text = it.File != null ? await File.ReadAllTextAsync(it.File) : (await Subscription.Fetch(it.Url!, Settings.EffectiveUserAgent)).Text;
                Subscription.Validate(text);
                Store.WriteProfileYaml(p.Id, text);
            }
            catch (KiteException e) { p.LastError = e.Message; }
            Store.WriteOverride(p.Id, it.Override);
            Profiles.Add(p);
            if (it.IsCurrent) current = p.Id;
            added++;
        }
        SaveProfiles();
        if (ActiveProfile == null && (current ?? Profiles.FirstOrDefault()?.Id) is { } id) await Activate(id);
        Notify(added == 0 ? "Nothing new to import." : $"Imported {added} profile{(added == 1 ? "" : "s")} from Clash Verge Rev.");
    }

    /// <summary><paramref name="quiet"/> is for background refreshes: a failure stays on the profile, it is not announced.</summary>
    public async Task Update(string id, bool quiet = false)
    {
        if (Profiles.Find(x => x.Id == id) is not { Url: { } url } p || !Updating.Add(id)) return;
        Raise(What.Profiles);
        try
        {
            var r = await Subscription.Fetch(url, p.UserAgent ?? Settings.EffectiveUserAgent, p.UpdateThroughProxy && State == CoreState.Running ? Settings.Core.MixedPort : null);
            Store.WriteProfileYaml(id, r.Text);
            p.Usage = r.Usage ?? p.Usage;
            p.HomeUrl = r.HomeUrl ?? p.HomeUrl;
            p.UpdateIntervalHours ??= r.UpdateIntervalHours ?? 24;
            p.UpdatedAt = DateTimeOffset.UtcNow;
            p.LastError = null;
            _failedAt.Remove(id);
            if (id == Settings.ActiveProfileId) await Reload();
        }
        catch (KiteException e)
        {
            p.LastError = e.Message;
            _failedAt[id] = DateTimeOffset.UtcNow;
            if (!quiet) Notify($"{p.Name}: {e.Message}", true);
        }
        finally { Updating.Remove(id); }
        SaveProfiles();
    }

    public async Task UpdateAll() { foreach (var p in Profiles.Where(p => p.IsRemote).ToList()) await Update(p.Id); }

    /// <summary>Refreshes what is due. A link that failed waits six hours before the next try.</summary>
    public async Task AutoUpdateTick()
    {
        if (!Settings.AutoUpdateProfiles) return;
        var now = DateTimeOffset.UtcNow;
        foreach (var p in Profiles.Where(p => p is { IsRemote: true, AutoUpdate: true }).ToList())
        {
            if (_failedAt.TryGetValue(p.Id, out var f) && now - f < TimeSpan.FromHours(6)) continue;
            if ((p.UpdatedAt ?? DateTimeOffset.MinValue) < now.AddHours(-(p.UpdateIntervalHours ?? 24))) await Update(p.Id, true);
        }
    }

    public async Task Activate(string id)
    {
        if (Profiles.All(p => p.Id != id)) return;
        Settings.ActiveProfileId = id;
        _selectedGroup = null;
        SaveSettings();
        Raise(What.Profiles);
        await Reload();
    }

    public async Task Remove(string id)
    {
        Profiles.RemoveAll(p => p.Id == id);
        Store.RemoveProfileFiles(id);
        SaveProfiles();
        if (Settings.ActiveProfileId != id) return;
        Settings.ActiveProfileId = Profiles.FirstOrDefault()?.Id;
        SaveSettings();
        await Reload();
    }

    public void Edited() => SaveProfiles();

    /// <summary>Saves an override (null: the global one) only if the profile it applies to still makes a config the core accepts.</summary>
    public async Task SaveOverride(string? id, string text)
    {
        ConfigBuilder.Check(text);
        if ((id ?? Settings.ActiveProfileId) is { } profile && Store.ProfileYaml(profile) is { } yaml)
        {
            var trial = ConfigBuilder.Build(yaml, id == null ? text : Store.Override(null), id == null ? Store.Override(profile) : text, Settings.Core, "check");
            var file = Path.Combine(Store.CoreDirectory, "config.check.yaml");
            Store.WriteAtomic(file, trial);
            try { if (await CoreProcess.Check(file, Store.CoreDirectory) is { } why) throw new KiteException(why); }
            finally { File.Delete(file); }
        }
        Store.WriteOverride(id, text);
        if (id == null || id == Settings.ActiveProfileId) await Reload();
    }
}
