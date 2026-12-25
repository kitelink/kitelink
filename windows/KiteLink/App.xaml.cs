using System.Text.Json;
using KiteCore;
using Microsoft.UI.Xaml;
using Microsoft.Win32;

namespace KiteLink;

public sealed partial class App : Application
{
    public static AppModel Model { get; private set; } = null!;
    public static MainWindow Window { get; private set; } = null!;
    private readonly string[] _args;
    private TrayIcon? _tray;

    public App(Store store, string[] args)
    {
        UnhandledException += (_, e) => { Program.Log(store, $"{e.Message}\n{e.Exception}"); e.Handled = Window != null; };
        InitializeComponent();
        _args = args;
        Model = new AppModel(store);
    }

    protected override async void OnLaunched(LaunchActivatedEventArgs launch)
    {
        try { Window = new MainWindow(); } catch (Exception e) { Program.Log(Model.Store, e); throw; }
        _tray = new TrayIcon(Model);
        if (!_args.Contains("--background")) Window.Reveal();
        _ = Remote.Serve(Model.Store, Commands.Run);
        if (Model.Settings.LaunchAtLogin) SetLaunchAtLogin(true);  // the app may have moved since
        await Model.Boot();
        if (_args.FirstOrDefault(a => !a.StartsWith("--")) is { } open) await Commands.Run([open]);
        var refresh = Window.DispatcherQueue.CreateTimer();
        refresh.Interval = TimeSpan.FromSeconds(4);
        // Automatic groups move on their own and health checks fill in latency; keep the lists current while they show.
        refresh.Tick += async (_, _) => { if (Window.AppWindow.IsVisible && Model.State == CoreState.Running) await Model.RefreshProxies(); };
        refresh.Start();
        var update = Window.DispatcherQueue.CreateTimer();
        update.Interval = TimeSpan.FromMinutes(15);
        update.Tick += async (_, _) => await Model.AutoUpdateTick();
        update.Start();
        await Model.AutoUpdateTick();
    }

    public void Quit()
    {
        _tray?.Dispose();
        Model.Shutdown();
        Environment.Exit(0);
    }

    private const string RunKey = @"Software\Microsoft\Windows\CurrentVersion\Run";

    public static void SetLaunchAtLogin(bool on)
    {
        // A second data folder (development) never takes over the sign-in entry.
        if (Environment.GetEnvironmentVariable("KITELINK_HOME") is not { Length: > 0 })
        {
            using var k = Registry.CurrentUser.CreateSubKey(RunKey);
            if (on) k.SetValue("KiteLink", $"\"{Environment.ProcessPath}\" --background"); else k.DeleteValue("KiteLink", false);
        }
        if (Model.Settings.LaunchAtLogin == on) return;
        Model.Settings.LaunchAtLogin = on;
        Model.SaveSettings();
    }
}

/// <summary>What <c>KiteLink.exe --…</c> can ask of the running app. Runs on the UI thread.</summary>
public static class Commands
{
    public const string Help = "--show | --hide | --background | --status | --system-proxy on|off | --mode rule|global|direct | --profile <name or id> | --select <group> <node> | --test <group> | --update | --restart | --quit | <link or .yaml file>";

    public static async Task<string> Run(string[] args)
    {
        var m = App.Model;
        switch (args)
        {
            case ["--show"]: App.Window.Reveal(); return "ok";
            case ["--hide"]: App.Window.AppWindow.Hide(); return "ok";
            case ["--status"]: return Status(m);
            case ["--system-proxy", "on" or "off"]: await m.SetSystemProxy(args[1] == "on"); return Status(m);
            case ["--mode", "rule" or "global" or "direct"]: await m.SetMode(args[1]); return Status(m);
            case ["--profile", var p]:
                var profile = m.Profiles.Find(x => x.Id == p || x.Name.Equals(p, StringComparison.OrdinalIgnoreCase)) ?? throw new KiteException($"no profile {p}");
                await m.Activate(profile.Id);
                return Status(m);
            case ["--select", var g, var n]: await m.Select(g, n); return Status(m);
            case ["--test", var g]: await m.TestGroup(g); return string.Join('\n', m.Groups.Find(x => x.Name == g) is { } group ? m.Nodes(group).Select(n => $"{m.DelayOf(n)?.ToString() ?? "-"}\t{n.Name}") : ["no such group"]);
            case ["--update"]: await m.UpdateAll(); return string.Join('\n', m.Profiles.Select(p => $"{p.Name}\t{p.LastError ?? "ok"}"));
            case ["--restart"]: await m.Restart(); return Status(m);
            case ["--quit"]: App.Window.DispatcherQueue.TryEnqueue(async () => { await Task.Delay(100); ((App)Application.Current).Quit(); }); return "ok";
            // Development: open a page, or save what the window shows.
            case ["--page", var page]: App.Window.Open(page); return "ok";
            case ["--snapshot", var file]: return await App.Window.Snapshot(file);
            case [var open] when !open.StartsWith('-'): return App.Window.HandleOpen(open);
            default: return "error: " + Help;
        }
    }

    private static string Status(AppModel m) => JsonSerializer.Serialize(new
    {
        state = m.State.ToString(), detail = m.StateDetail, profile = m.ActiveProfile?.Name, mode = m.Settings.Core.Mode, mixedPort = m.Settings.Core.MixedPort,
        systemProxy = m.Settings.SystemProxy, windowsPointsAtUs = SystemProxy.IsEnabled(m.Settings.Core.MixedPort),
        groups = m.Groups.ToDictionary(g => g.Name, g => g.Now),
    }, Store.Json);
}
