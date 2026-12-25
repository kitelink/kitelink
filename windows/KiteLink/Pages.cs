using System.Collections.ObjectModel;
using System.Diagnostics;
using KiteCore;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;

namespace KiteLink;

/// <summary>Shared pieces of the drawer pages: cards in the look of Windows Settings.</summary>
internal static class Ui
{
    public static Brush Brush(string key) => (Brush)Application.Current.Resources[key];
    public static TextBlock Text(string s, double size = 14, string brush = "TextFillColorPrimaryBrush", bool bold = false) => new()
    {
        Text = s, FontSize = size, Foreground = Brush(brush), TextWrapping = TextWrapping.Wrap, FontWeight = bold ? Microsoft.UI.Text.FontWeights.SemiBold : Microsoft.UI.Text.FontWeights.Normal,
    };
    public static TextBlock Caption(string s, string brush = "TextFillColorSecondaryBrush") => Text(s, 12, brush);
    public static TextBlock Header(string s) { var t = Text(s, 14, bold: true); t.Margin = new Thickness(2, 18, 0, 2); return t; }

    public static Border Card(UIElement content, bool selected = false) => new()
    {
        Child = content, Padding = new Thickness(16, 9, 16, 9), CornerRadius = new CornerRadius(6), BorderThickness = new Thickness(1),
        Background = Brush(selected ? "KiteSelected" : "CardBackgroundFillColorDefaultBrush"), BorderBrush = Brush(selected ? "KiteSelectedStroke" : "CardStrokeColorDefaultBrush"),
    };

    public static Border Setting(string title, string? about, FrameworkElement control)
    {
        var g = new Grid { ColumnSpacing = 16, ColumnDefinitions = { new() { Width = new GridLength(1, GridUnitType.Star) }, new() { Width = GridLength.Auto } } };
        var left = new StackPanel { VerticalAlignment = VerticalAlignment.Center, Spacing = 1, Children = { Text(title) } };
        if (about != null) left.Children.Add(Caption(about));
        control.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(control, 1);
        g.Children.Add(left);
        g.Children.Add(control);
        var card = Card(g);
        card.MinHeight = 54;
        return card;
    }

    public static ToggleSwitch Switch(bool on, Action<bool> set)
    {
        var t = new ToggleSwitch { IsOn = on, OnContent = "", OffContent = "", MinWidth = 0, Width = 44, Margin = new Thickness(0, -4, 0, -4) };
        t.Toggled += (_, _) => set(t.IsOn);
        return t;
    }

    public static Button Icon(string glyph, string tip, Action run)
    {
        var b = new Button { Style = (Style)Application.Current.Resources["IconButton"], Content = new FontIcon { Glyph = glyph, FontSize = 14 } };
        ToolTipService.SetToolTip(b, tip);
        Microsoft.UI.Xaml.Automation.AutomationProperties.SetName(b, tip);
        b.Click += (_, _) => run();
        return b;
    }

    public static Button Button(string text, Action run) { var b = new Button { Content = text }; b.Click += (_, _) => run(); return b; }

    public static ScrollViewer Page(StackPanel body)
    {
        body.Spacing = 4;
        body.Padding = new Thickness(20, 0, 20, 24);
        // Centred by the columns: a stretched panel with a MaxWidth is placed by its desired width.
        var g = new Grid { ColumnDefinitions = { new() { Width = new GridLength(1, GridUnitType.Star) }, new() { Width = new GridLength(100, GridUnitType.Star), MaxWidth = 860 }, new() { Width = new GridLength(1, GridUnitType.Star) } } };
        Grid.SetColumn(body, 1);
        g.Children.Add(body);
        return new ScrollViewer { Content = g, HorizontalScrollMode = ScrollMode.Disabled, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
    }

    /// <summary>Opens a web page. The address may come from a provider, so nothing but http(s) reaches the shell.</summary>
    public static void Browse(string url)
    {
        if (Uri.TryCreate(url, UriKind.Absolute, out var u) && u.Scheme is "http" or "https") Process.Start(new ProcessStartInfo(u.AbsoluteUri) { UseShellExecute = true });
    }
}

/// <summary>Manage profiles: use, update, edit, override, delete, add.</summary>
public sealed partial class ProfilesPage : UserControl, IDisposable
{
    private static AppModel M => App.Model;
    private readonly StackPanel _list = new() { Spacing = 6 };

    public ProfilesPage()
    {
        var add = new DropDownButton { Content = "Add" };
        var menu = new MenuFlyout();
        void Item(string text, Func<Task> run) { var i = new MenuFlyoutItem { Text = text }; i.Click += async (_, _) => await run(); menu.Items.Add(i); }
        Item("Subscription link…", () => Dialogs.Import(XamlRoot));
        Item("Profile file…", () => App.Window.PickFile());
        if (VergeImport.IsInstalled()) Item("From Clash Verge Rev…", () => Dialogs.Verge(XamlRoot));
        add.Flyout = menu;
        var bar = new StackPanel
        {
            Orientation = Orientation.Horizontal, Spacing = 8, Margin = new Thickness(0, 0, 0, 10),
            Children = { add, Ui.Button("Update all", async () => await M.UpdateAll()), Ui.Button("Global override…", async () => await Dialogs.Override(XamlRoot, null)) },
        };
        Content = Ui.Page(new StackPanel { Children = { bar, _list } });
        M.Changed += OnChanged;
        Fill();
    }

    public void Dispose() => M.Changed -= OnChanged;
    private void OnChanged(AppModel.What w) { if ((w & AppModel.What.Profiles) != 0) Fill(); }

    private void Fill()
    {
        _list.Children.Clear();
        foreach (var p in M.Profiles)
        {
            var active = p.Id == M.Settings.ActiveProfileId;
            var g = new Grid { ColumnSpacing = 12, ColumnDefinitions = { new() { Width = GridLength.Auto }, new() { Width = new GridLength(1, GridUnitType.Star) }, new() { Width = GridLength.Auto } } };
            var use = new RadioButton { IsChecked = active, MinWidth = 0, GroupName = "active", VerticalAlignment = VerticalAlignment.Top };
            Microsoft.UI.Xaml.Automation.AutomationProperties.SetName(use, $"Use {p.Name}");
            use.Checked += async (_, _) => { if (p.Id != M.Settings.ActiveProfileId) await M.Activate(p.Id); };
            var info = new StackPanel { Spacing = 5, Margin = new Thickness(0, 5, 0, 2), Children = { Ui.Text(p.Name, bold: true) } };
            if (p.Usage is { Total: > 0 } u)
            {
                info.Children.Add(new ProgressBar { Value = (u.Fraction ?? 0) * 100, Width = 260, HorizontalAlignment = HorizontalAlignment.Left, ShowError = u.Fraction > 0.95 });
                var expired = u.Expire < DateTimeOffset.UtcNow;
                info.Children.Add(Ui.Caption($"{Format.Bytes(u.Used)} of {Format.Bytes(u.Total!.Value)}" + (u.Expire is { } x ? $" · {(expired ? "expired" : "expires")} {x.LocalDateTime:d}" : ""), expired ? "SystemFillColorCriticalBrush" : "TextFillColorSecondaryBrush"));
            }
            var line = new List<string>();
            if (!p.IsRemote) line.Add("from a file");
            if (p.UpdatedAt is { } at) line.Add($"updated {Format.Relative(at)}");
            if (p is { IsRemote: true, UpdateIntervalHours: { } h }) line.Add(p.AutoUpdate ? $"every {h} h" : "updated by hand");
            info.Children.Add(Ui.Caption(string.Join(" · ", line)));
            if (p.LastError != null) info.Children.Add(Ui.Caption(p.LastError, "SystemFillColorCriticalBrush"));
            var tools = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 2, VerticalAlignment = VerticalAlignment.Top };
            if (M.Updating.Contains(p.Id)) tools.Children.Add(new ProgressRing { Width = 16, Height = 16, Margin = new Thickness(9, 0, 9, 0) });
            else if (p.IsRemote) tools.Children.Add(Ui.Icon("\uE72C", "Update now", async () => await M.Update(p.Id)));
            if (p.HomeUrl != null) tools.Children.Add(Ui.Icon("\uE774", "Open the provider's panel", () => Ui.Browse(p.HomeUrl)));
            tools.Children.Add(Ui.Icon("\uE9E9", "Override", async () => await Dialogs.Override(XamlRoot, p)));
            tools.Children.Add(Ui.Icon("\uE70F", "Edit", async () => await Dialogs.Edit(XamlRoot, p)));
            tools.Children.Add(Ui.Icon("\uE74D", "Delete", async () =>
            {
                if (await Dialogs.Confirm(XamlRoot, $"Delete {p.Name}?", "Its file and override are removed. The subscription on the provider's side is not affected.", "Delete")) await M.Remove(p.Id);
            }));
            Grid.SetColumn(info, 1);
            Grid.SetColumn(tools, 2);
            g.Children.Add(use);
            g.Children.Add(info);
            g.Children.Add(tools);
            _list.Children.Add(Ui.Card(g, active));
        }
    }
}

public sealed partial class SettingsPage : UserControl
{
    private static AppModel M => App.Model;

    public SettingsPage()
    {
        var s = M.Settings;
        var c = s.Core;
        void Save(Action change) { change(); M.SaveSettings(); }
        async void Reload(Action change) { Save(change); if (M.State == CoreState.Running) await M.Reload(); }
        TextBox Box(string text, double width, Action<string> set, string hint = "")
        {
            var t = new TextBox { Text = text, Width = width, PlaceholderText = hint, IsSpellCheckEnabled = false };
            t.LostFocus += (_, _) => { if (t.Text != text) { text = t.Text; set(t.Text.Trim()); } };
            return t;
        }
        NumberBox Port(int value, Func<int> other, Action<int> set)
        {
            var n = new NumberBox { Value = value, Minimum = 1, Maximum = 65535, Width = 120 };
            n.ValueChanged += async (_, e) =>
            {
                if (double.IsNaN(e.NewValue) || (int)e.NewValue == other()) { n.Value = e.OldValue; return; }
                if (e.NewValue == e.OldValue) return;
                set((int)e.NewValue);
                await M.ApplyListeners();
            };
            return n;
        }
        var level = new ComboBox { ItemsSource = new[] { "silent", "error", "warning", "info", "debug" }, SelectedItem = c.LogLevel, Width = 120 };
        level.SelectionChanged += (_, _) => Reload(() => c.LogLevel = (string)level.SelectedItem);
        var bypass = new TextBox { Text = s.Bypass, TextWrapping = TextWrapping.Wrap, IsSpellCheckEnabled = false, FontFamily = (FontFamily)Application.Current.Resources["Mono"], FontSize = 12 };
        bypass.LostFocus += async (_, _) => { if (bypass.Text != s.Bypass) await M.SetBypass(bypass.Text.Trim()); };

        Content = Ui.Page(new StackPanel
        {
            Children =
            {
                Ui.Setting("Launch at sign-in", "Starts in the taskbar corner, without the window", Ui.Switch(s.LaunchAtLogin, App.SetLaunchAtLogin)),
                Ui.Setting("Start the proxy when KiteLink opens", null, Ui.Switch(s.StartProxyOnLaunch, v => Save(() => s.StartProxyOnLaunch = v))),
                Ui.Setting("Update subscriptions automatically", null, Ui.Switch(s.AutoUpdateProfiles, v => Save(() => s.AutoUpdateProfiles = v))),
                Ui.Setting("Subscription User-Agent", "Providers choose what to send by the start of this", Box(s.SubscriptionUserAgent, 300, v => Save(() => s.SubscriptionUserAgent = v), AppSettings.DefaultUserAgent)),
                Ui.Header("Proxy"),
                Ui.Setting("Mixed port", "HTTP and SOCKS on one port", Port(c.MixedPort, () => c.ControllerPort, v => c.MixedPort = v)),
                Ui.Setting("Allow connections from the LAN", null, Ui.Switch(c.AllowLan, async v => { c.AllowLan = v; await M.ApplyListeners(); })),
                Ui.Card(new StackPanel { Spacing = 8, Children = { Ui.Text("System Proxy bypass"), Ui.Caption("Hosts and networks that skip the proxy, comma separated."), bypass } }),
                Ui.Setting("Latency test URL", null, Box(c.LatencyUrl, 300, v => Save(() => c.LatencyUrl = v))),
                Ui.Header("Core"),
                Ui.Setting(M.StateLabel, $"Controller on 127.0.0.1", Port(c.ControllerPort, () => c.MixedPort, v => c.ControllerPort = v)),
                Ui.Setting("Log level", null, level),
                Ui.Setting("IPv6", null, Ui.Switch(c.Ipv6, v => Reload(() => c.Ipv6 = v))),
                Ui.Setting("Unified delay", "Latency without the handshake, so nodes compare fairly", Ui.Switch(c.UnifiedDelay, v => Reload(() => c.UnifiedDelay = v))),
                Ui.Setting("TCP concurrent", null, Ui.Switch(c.TcpConcurrent, v => Reload(() => c.TcpConcurrent = v))),
                Ui.Setting("Geo data", "Databases for GEOIP and GEOSITE rules", Ui.Button("Update", async () =>
                {
                    if (M.Api == null) return;
                    try { await M.Api.UpdateGeo(); M.Notify("Geo data updated."); } catch (KiteException e) { M.Notify(e.Message, true); }
                })),
                Ui.Setting("Data folder", M.Store.Root, Ui.Button("Open", () => Process.Start(new ProcessStartInfo(M.Store.Root) { UseShellExecute = true }))),
                Ui.Header("About"),
                Ui.Setting($"KiteLink {typeof(App).Assembly.GetName().Version?.ToString(3)}", "A native proxy client for Clash and mihomo profiles. MIT License.", Ui.Button("GitHub", () => Ui.Browse("https://github.com/kitelink/kitelink"))),
            },
        });
    }
}

/// <summary>Logs and connections, for the days something is wrong.</summary>
public sealed partial class ConsolePage : UserControl, IDisposable
{
    private static AppModel M => App.Model;
    private readonly ObservableCollection<string> _rows = [];
    private readonly ListView _list = new() { SelectionMode = ListViewSelectionMode.Extended, Padding = new Thickness(8, 0, 8, 8) };
    private readonly TextBlock _summary = Ui.Caption("");
    private readonly TextBox _filter = new() { PlaceholderText = "Filter", Width = 200 };
    private readonly List<string> _log = [];
    private CancellationTokenSource _cts = new();
    private bool _connections;

    public ConsolePage()
    {
        var tabs = new SelectorBar { Items = { new SelectorBarItem { Text = "Logs" }, new SelectorBarItem { Text = "Connections" } } };
        tabs.SelectedItem = tabs.Items[0];
        tabs.SelectionChanged += (_, _) => { _connections = tabs.SelectedItem == tabs.Items[1]; Listen(); };
        _summary.VerticalAlignment = VerticalAlignment.Center;
        var bar = new Grid { Padding = new Thickness(16, 0, 16, 8), ColumnSpacing = 8, ColumnDefinitions = { new() { Width = GridLength.Auto }, new() { Width = new GridLength(1, GridUnitType.Star) }, new() { Width = GridLength.Auto }, new() { Width = GridLength.Auto }, new() { Width = GridLength.Auto } } };
        var close = Ui.Button("Close all", async () => { try { if (M.Api != null) await M.Api.CloseAllConnections(); } catch (KiteException) { } });
        var file = Ui.Button("Open log file", () => Process.Start(new ProcessStartInfo("notepad.exe", $"\"{M.Store.CoreLog}\"")));
        FrameworkElement[] parts = [tabs, _summary, _filter, close, file];
        for (var i = 0; i < parts.Length; i++) { parts[i].VerticalAlignment = VerticalAlignment.Center; Grid.SetColumn(parts[i], i); bar.Children.Add(parts[i]); }
        _list.ItemsSource = _rows;
        _list.ItemTemplate = (DataTemplate)Microsoft.UI.Xaml.Markup.XamlReader.Load("<DataTemplate xmlns=\"http://schemas.microsoft.com/winfx/2006/xaml/presentation\"><TextBlock Text=\"{Binding}\" FontFamily=\"Cascadia Mono, Consolas\" FontSize=\"12\" TextTrimming=\"CharacterEllipsis\" ToolTipService.ToolTip=\"{Binding}\" /></DataTemplate>");
        var style = new Style(typeof(ListViewItem)) { BasedOn = (Style)Application.Current.Resources["DefaultListViewItemStyle"] };
        style.Setters.Add(new Setter(MinHeightProperty, 24.0));
        _list.ItemContainerStyle = style;
        _list.ItemContainerTransitions = [];
        _filter.TextChanged += (_, _) => { if (!_connections) Refill(); };
        var g = new Grid { RowDefinitions = { new() { Height = GridLength.Auto }, new() { Height = new GridLength(1, GridUnitType.Star) } } };
        Grid.SetRow(_list, 1);
        g.Children.Add(bar);
        g.Children.Add(_list);
        Content = g;
        M.Changed += OnChanged;
        // What the core has already said, then what it says from now on.
        try { using var r = new StreamReader(new FileStream(M.Store.CoreLog, FileMode.Open, FileAccess.Read, FileShare.ReadWrite | FileShare.Delete)); _log.AddRange(r.ReadToEnd().Split('\n', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries).TakeLast(300).Select(Tidy)); } catch (IOException) { }
        Listen();
    }

    public void Dispose() { M.Changed -= OnChanged; _cts.Cancel(); }
    private CoreState _seen = M.State;
    private void OnChanged(AppModel.What w) { if ((w & AppModel.What.State) != 0 && _seen != M.State) { _seen = M.State; Listen(); } }

    /// <summary>The core's own log line in the shape of the live ones: time, level, message.</summary>
    private static string Tidy(string l) => Line().Match(l) is { Success: true } m ? $"{m.Groups[1].Value} {m.Groups[2].Value.ToUpperInvariant(),-7} {m.Groups[3].Value.TrimEnd('"').Replace("\\\"", "\"")}" : l;
    [System.Text.RegularExpressions.GeneratedRegex("^time=\"[^T]*T(\\d\\d:\\d\\d:\\d\\d)[^\"]*\" level=(\\w+) msg=\"?(.*)$")] private static partial System.Text.RegularExpressions.Regex Line();

    private bool Match(string s) => _filter.Text.Length == 0 || s.Contains(_filter.Text, StringComparison.OrdinalIgnoreCase);
    private void Refill() { _rows.Clear(); foreach (var l in _log.Where(Match)) _rows.Add(l); if (_rows.Count > 0) _list.ScrollIntoView(_rows[^1]); }

    private async void Listen()
    {
        _cts.Cancel();
        var cts = _cts = new CancellationTokenSource();
        _rows.Clear();
        _summary.Text = "";
        if (!_connections) Refill();
        if (M.Api is not { } api || M.State != CoreState.Running) return;
        try
        {
            if (_connections)
                await foreach (var s in api.ConnectionStream(cts.Token))
                {
                    if (cts.IsCancellationRequested) return;
                    var all = (s.Connections ?? []).OrderByDescending(c => c.Start).ToList();
                    _summary.Text = $"{all.Count} connections · ↓ {Format.Bytes(s.DownloadTotal)} ↑ {Format.Bytes(s.UploadTotal)}";
                    var lines = all.Select(c => $"{c.Target,-48} {c.Metadata.Process ?? "",-20} {c.Chains.FirstOrDefault() ?? "",-24} {c.Rule}{(c.RulePayload.Length > 0 ? "," + c.RulePayload : "")}  ↓{Format.Bytes(c.Download)} ↑{Format.Bytes(c.Upload)}").Where(Match).ToList();
                    for (var i = 0; i < lines.Count; i++) if (i >= _rows.Count) _rows.Add(lines[i]); else if (_rows[i] != lines[i]) _rows[i] = lines[i];
                    while (_rows.Count > lines.Count) _rows.RemoveAt(_rows.Count - 1);
                }
            else
                await foreach (var l in api.LogStream(M.Settings.Core.LogLevel == "silent" ? "info" : M.Settings.Core.LogLevel, cts.Token))
                {
                    if (cts.IsCancellationRequested) return;
                    var line = $"{DateTime.Now:HH:mm:ss} {l.Type.ToUpperInvariant(),-7} {l.Payload}";
                    _log.Add(line);
                    if (_log.Count > 2000) { _log.RemoveRange(0, 500); Refill(); }
                    else if (Match(line)) { _rows.Add(line); _list.ScrollIntoView(line); }
                }
        }
        catch (Exception) { /* cancelled, or the core went away: State says which */ }
    }
}
