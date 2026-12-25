using System.Collections.ObjectModel;
using System.Runtime.InteropServices;
using KiteCore;
using Microsoft.UI.Input;
using Microsoft.UI.Windowing;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Windows.ApplicationModel.DataTransfer;
using Windows.Graphics;
using Windows.Storage;

namespace KiteLink;

/// <summary>The window is the node list: groups on the left, the selected group's nodes on the right.</summary>
public sealed partial class MainWindow : Window
{
    private static AppModel M => App.Model;
    public ObservableCollection<GroupRow> Groups { get; } = [];
    public ObservableCollection<NodeRow> Nodes { get; } = [];
    private bool _filling;
    private string? _scrolledTo;
    private readonly Microsoft.UI.Dispatching.DispatcherQueueTimer _toastTimer;

    public MainWindow()
    {
        InitializeComponent();
        ExtendsContentIntoTitleBar = true;
        SetTitleBar(Bar);
        AppWindow.TitleBar.PreferredHeightOption = TitleBarHeightOption.Tall;
        AppWindow.SetIcon(Path.Combine(AppContext.BaseDirectory, "Assets", "KiteLink.ico"));
        var scale = GetDpiForWindow(Hwnd) / 96.0;
        AppWindow.Resize(new SizeInt32((int)(980 * scale), (int)(640 * scale)));
        if (AppWindow.Presenter is OverlappedPresenter p) { p.PreferredMinimumWidth = (int)(820 * scale); p.PreferredMinimumHeight = (int)(500 * scale); }
        // Closing leaves KiteLink in the taskbar corner; Quit is in its menu.
        AppWindow.Closing += (_, e) => { e.Cancel = true; AppWindow.Hide(); };
        Bar.SizeChanged += (_, _) => LayoutBar();
        Bar.Loaded += (_, _) => LayoutBar();
        foreach (var e in new FrameworkElement[] { ProfileButton, Mode, ProxySwitchBox, More }) e.SizeChanged += (_, _) => LayoutBar();
        Root.ActualThemeChanged += (_, _) => { FillState(); FillNodes(true); };

        Side.Width = new GridLength(Math.Clamp(M.Settings.SidebarWidth, SplitGrip.Min, SplitGrip.Max));
        Grip.Target = Side;
        Grip.Committed += w => { M.Settings.SidebarWidth = w; M.SaveSettings(); };
        _toastTimer = DispatcherQueue.CreateTimer();
        _toastTimer.IsRepeating = false;
        _toastTimer.Tick += (_, _) => Toast.IsOpen = false;

        M.Changed += what =>
        {
            if ((what & (AppModel.What.State | AppModel.What.Settings | AppModel.What.Profiles)) != 0) FillState();
            if ((what & (AppModel.What.Proxies | AppModel.What.State)) != 0) { FillGroups(); FillNodes(); }
            if ((what & AppModel.What.Traffic) != 0 && AppWindow.IsVisible) FillTraffic();
        };
        M.Notice += (text, error) =>
        {
            Toast.Message = text;
            Toast.Severity = error ? InfoBarSeverity.Error : InfoBarSeverity.Success;
            Toast.IsOpen = true;
            _toastTimer.Interval = TimeSpan.FromSeconds(error ? 8 : 3);
            _toastTimer.Start();
        };
        FillState();
        FillTraffic();
    }

    private nint Hwnd => WinRT.Interop.WindowNative.GetWindowHandle(this);

    public void Reveal()
    {
        AppWindow.Show();
        if (AppWindow.Presenter is OverlappedPresenter { State: OverlappedPresenterState.Minimized } p) p.Restore();
        Activate();
        SetForegroundWindow(Hwnd);
        _ = M.RefreshProxies();
    }

    public void Toggle() { if (AppWindow.IsVisible && GetForegroundWindow() == Hwnd) AppWindow.Hide(); else Reveal(); }

    /// <summary>The bar drags the window, except where a control sits.</summary>
    private void LayoutBar()
    {
        if (Root.XamlRoot is not { } root) return;
        var scale = root.RasterizationScale;
        CaptionInset.Width = new GridLength(Math.Max(0, AppWindow.TitleBar.RightInset / scale));
        var rects = new FrameworkElement[] { ProfileButton, Mode, ProxySwitchBox, More }.Where(e => e.Visibility == Visibility.Visible && e.ActualWidth > 0).Select(e =>
        {
            var r = e.TransformToVisual(null).TransformBounds(new(0, 0, e.ActualWidth, e.ActualHeight));
            return new RectInt32((int)(r.X * scale), (int)(r.Y * scale), (int)Math.Ceiling(r.Width * scale), (int)Math.Ceiling(r.Height * scale));
        }).ToArray();
        InputNonClientPointerSource.GetForWindowId(AppWindow.Id).SetRegionRects(NonClientRegionKind.Passthrough, rects);
    }

    // ---- what is shown

    private void FillState()
    {
        _filling = true;
        var empty = M.Profiles.Count == 0;
        Welcome.Visibility = empty ? Visibility.Visible : Visibility.Collapsed;
        Main.Visibility = empty ? Visibility.Collapsed : Visibility.Visible;
        ProfileButton.Visibility = Mode.Visibility = ProxySwitchBox.Visibility = Main.Visibility;
        WelcomeVerge.Visibility = VergeImport.IsInstalled() ? Visibility.Visible : Visibility.Collapsed;
        ProfileName.Text = M.ActiveProfile?.Name ?? "No profile";
        Mode.SelectedItem = Mode.Items.FirstOrDefault(i => (string)i.Tag == M.Settings.Core.Mode);
        ProxySwitch.IsOn = M.Settings.SystemProxy;
        Dot.Fill = (Microsoft.UI.Xaml.Media.Brush)Application.Current.Resources[M.State switch
        {
            CoreState.Running => M.Settings.SystemProxy ? "SystemFillColorSuccessBrush" : "SystemFillColorCautionBrush",
            CoreState.Starting => "SystemFillColorCautionBrush", CoreState.Failed => "SystemFillColorCriticalBrush", _ => "SystemFillColorNeutralBrush",
        }];
        ToolTipService.SetToolTip(ProxySwitchBox, M.StateLabel);
        CoreFailed.IsOpen = M.State == CoreState.Failed;
        CoreFailed.Visibility = CoreFailed.IsOpen ? Visibility.Visible : Visibility.Collapsed;
        CoreFailed.Message = M.State == CoreState.Failed ? M.StateDetail : "";
        CoreItem.Text = M.State == CoreState.Running ? "Restart core" : "Start core";
        PortButton.Content = $":{M.Settings.Core.MixedPort}";
        ToolTipService.SetToolTip(PortButton, $"127.0.0.1:{M.Settings.Core.MixedPort} (HTTP + SOCKS) · {M.StateLabel} — click to copy the PowerShell proxy command");
        Idle.Visibility = !empty && M.State is CoreState.Stopped or CoreState.Starting ? Visibility.Visible : Visibility.Collapsed;
        IdleRing.IsActive = M.State == CoreState.Starting;
        IdleRing.Visibility = M.State == CoreState.Starting ? Visibility.Visible : Visibility.Collapsed;
        IdleStart.Visibility = M.State == CoreState.Stopped ? Visibility.Visible : Visibility.Collapsed;
        IdleText.Text = M.State == CoreState.Starting ? "Starting…" : "Proxy is off";
        _filling = false;
    }

    private void FillTraffic() => Rates.Text = $"↓ {Format.Bytes(M.Traffic.Down)}/s  ↑ {Format.Bytes(M.Traffic.Up)}/s";

    private void FillGroups()
    {
        _filling = true;
        Sync(Groups, M.Groups.Select(g => g.Name).ToList(), r => r.Name, n => new GroupRow { Name = n });
        for (var i = 0; i < Groups.Count; i++) Groups[i].Set(M.Groups[i]);
        GroupList.SelectedIndex = M.CurrentGroup is { } c ? M.Groups.IndexOf(c) : -1;
        _filling = false;
    }

    private void FillNodes(bool force = false)
    {
        var g = M.CurrentGroup;
        NodeBar.Visibility = g == null ? Visibility.Collapsed : Visibility.Visible;
        if (g == null) { Nodes.Clear(); _scrolledTo = null; return; }
        GroupTitle.Text = g.Name;
        var nodes = M.Nodes(g).ToList();
        GroupInfo.Text = $"{g.TypeLabel} · {nodes.Count}";
        UnfixButton.Visibility = g is { IsAutomatic: true, IsFixed: true } ? Visibility.Visible : Visibility.Collapsed;
        var testing = M.Testing.Contains(g.Name);
        TestButton.IsEnabled = !testing;
        TestRing.IsActive = testing;
        TestIcon.Visibility = testing ? Visibility.Collapsed : Visibility.Visible;
        if (Filter.Text.Trim() is { Length: > 0 } f)
            nodes = [.. nodes.Where(n => n.Name.Contains(f, StringComparison.OrdinalIgnoreCase) || n.TypeLabel.Contains(f, StringComparison.OrdinalIgnoreCase) || string.Equals(NodeName.Parse(n.Name).Region, f, StringComparison.OrdinalIgnoreCase))];
        if (Sort.IsChecked == true) nodes = [.. nodes.OrderBy(n => M.DelayOf(n) is > 0 and var d ? d : int.MaxValue)];
        Sync(Nodes, nodes.Select(n => n.Name).ToList(), r => r.Name, n => new NodeRow { Name = n });
        for (var i = 0; i < nodes.Count; i++) Nodes[i].Set(nodes[i], M.DelayOf(nodes[i]), g.Now == nodes[i].Name, M.Testing.Contains(nodes[i].Name), force);
        // Open a group on the node it is using, not at the top of a hundred nodes.
        if (_scrolledTo == g.Name) return;
        _scrolledTo = g.Name;
        var at = nodes.FindIndex(n => n.Name == g.Now);
        DispatcherQueue.TryEnqueue(Microsoft.UI.Dispatching.DispatcherQueuePriority.Low, () =>
        {
            if (at < 0 || at >= Nodes.Count) { NodeScroll.ChangeView(null, 0, null, true); return; }
            var columns = Math.Max(1, (int)((NodeRepeater.ActualWidth + 6) / 232));
            NodeScroll.ChangeView(null, Math.Max(0, at / columns * 58 - NodeScroll.ViewportHeight / 2 + 26), null, true);
        });
    }

    /// <summary>Makes the rows match the names with as few changes as the common cases need.</summary>
    private static void Sync<T>(ObservableCollection<T> rows, List<string> names, Func<T, string> name, Func<string, T> make)
    {
        if (rows.Count == names.Count && rows.Select(name).SequenceEqual(names)) return;
        var old = new Dictionary<string, T>();
        foreach (var r in rows) old.TryAdd(name(r), r);
        rows.Clear();
        foreach (var n in names) rows.Add(old.Remove(n, out var r) ? r : make(n));
    }

    // ---- actions

    private async void Mode_Changed(SelectorBar s, SelectorBarSelectionChangedEventArgs e) { if (!_filling && s.SelectedItem?.Tag is string m) await M.SetMode(m); }
    private async void ProxySwitch_Toggled(object s, RoutedEventArgs e) { if (!_filling && ProxySwitch.IsOn != M.Settings.SystemProxy) await M.SetSystemProxy(ProxySwitch.IsOn); }
    private void Group_Changed(object s, SelectionChangedEventArgs e) { if (!_filling && GroupList.SelectedItem is GroupRow g) M.SelectedGroup = g.Name; }
    private async void Node_Click(object s, RoutedEventArgs e) { if (M.CurrentGroup is { } g) await M.Select(g.Name, ((NodeRow)((FrameworkElement)s).Tag).Name); }
    private async void NodeTest_Click(object s, RoutedEventArgs e) => await M.TestNode(((NodeRow)((FrameworkElement)s).Tag).Name);
    private void NodeCopy_Click(object s, RoutedEventArgs e) => Copy(((NodeRow)((FrameworkElement)s).Tag).Name);
    private async void Unfix_Click(object s, RoutedEventArgs e) { if (M.CurrentGroup is { } g) await M.Unfix(g.Name); }
    private async void Test_Click(object s, RoutedEventArgs e) { if (M.CurrentGroup is { } g) await M.TestGroup(g.Name); }
    private void Filter_Changed(object s, TextChangedEventArgs e) => FillNodes();
    private void Find_Invoked(KeyboardAccelerator s, KeyboardAcceleratorInvokedEventArgs e) { Filter.Focus(FocusState.Keyboard); e.Handled = true; }
    private void Sort_Click(object s, RoutedEventArgs e) => FillNodes();
    private async void Restart_Click(object s, RoutedEventArgs e) => await M.Restart();
    private void Quit_Click(object s, RoutedEventArgs e) => ((App)Application.Current).Quit();
    private async void Add_Click(object s, RoutedEventArgs e) => await Dialogs.Import(Root.XamlRoot);
    private async void Verge_Click(object s, RoutedEventArgs e) => await Dialogs.Verge(Root.XamlRoot);
    private async void File_Click(object s, RoutedEventArgs e) => await PickFile();
    private void Page_Click(object s, RoutedEventArgs e) => Open((string)((FrameworkElement)s).Tag);
    private void Back_Click(object s, RoutedEventArgs e) => Open("nodes");
    private void Port_Click(object s, RoutedEventArgs e) => CopyShellCommand();

    public void CopyShellCommand()
    {
        var p = $"http://127.0.0.1:{M.Settings.Core.MixedPort}";
        Copy($"$env:HTTPS_PROXY='{p}'; $env:HTTP_PROXY='{p}'; $env:ALL_PROXY='{p}'");
        M.Notify("Copied the PowerShell proxy command.");
    }

    private static void Copy(string text) { var d = new DataPackage(); d.SetText(text); Clipboard.SetContent(d); }

    private void ProfileMenu_Opening(object s, object e)
    {
        ProfileMenu.Items.Clear();
        foreach (var p in M.Profiles)
        {
            var i = new RadioMenuFlyoutItem { Text = p.Name, IsChecked = p.Id == M.Settings.ActiveProfileId, GroupName = "profile" };
            i.Click += async (_, _) => await M.Activate(p.Id);
            ProfileMenu.Items.Add(i);
        }
        ProfileMenu.Items.Add(new MenuFlyoutSeparator());
        var add = new MenuFlyoutItem { Text = "Add subscription…" };
        add.Click += Add_Click;
        ProfileMenu.Items.Add(add);
        var manage = new MenuFlyoutItem { Text = "Manage profiles" };
        manage.Click += (_, _) => Open("profiles");
        ProfileMenu.Items.Add(manage);
    }

    /// <summary>nodes, profiles, console or settings.</summary>
    public void Open(string page)
    {
        (Page.Content as IDisposable)?.Dispose();
        Page.Content = page switch { "profiles" => new ProfilesPage(), "console" => new ConsolePage(), "settings" => new SettingsPage(), _ => null };
        PageTitle.Text = Page.Content == null ? "" : char.ToUpperInvariant(page[0]) + page[1..];
        PageHost.Visibility = Page.Content == null ? Visibility.Collapsed : Visibility.Visible;
        if (Page.Content != null) Main.Visibility = Welcome.Visibility = Visibility.Collapsed; else FillState();
    }

    public async Task PickFile()
    {
        var p = new Windows.Storage.Pickers.FileOpenPicker { FileTypeFilter = { ".yaml", ".yml" } };
        WinRT.Interop.InitializeWithWindow.Initialize(p, Hwnd);
        if (await p.PickSingleFileAsync() is { } f) await AddFile(f.Path);
    }

    private static async Task AddFile(string path)
    {
        try { await M.AddFile(path); } catch (Exception e) when (e is KiteException or IOException or UnauthorizedAccessException) { M.Notify(e.Message, true); }
    }

    /// <summary>clash://install-config?url=…, clashmeta://…, kitelink://install?url=…, or a profile file. A link only fills the dialog in.</summary>
    public string HandleOpen(string what)
    {
        Reveal();
        if (File.Exists(what)) { _ = AddFile(what); return "ok"; }
        if (!Uri.TryCreate(what, UriKind.Absolute, out var u)) return "error: neither a link nor a file";
        var link = what;
        string? name = null;
        if (u.Scheme is "clash" or "clashmeta" or "kitelink")
        {
            var q = u.Query.TrimStart('?').Split('&').Select(x => x.Split('=', 2)).Where(x => x.Length == 2).GroupBy(x => x[0]).ToDictionary(x => x.Key, x => Uri.UnescapeDataString(x.First()[1]));
            if (!q.TryGetValue("url", out link!)) return "error: no url in the link";
            name = q.GetValueOrDefault("name");
        }
        else if (u.Scheme is not ("http" or "https")) return "error: not a subscription link";
        DispatcherQueue.TryEnqueue(async () => await Dialogs.Import(Root.XamlRoot, link, name));
        return "ok";
    }

    private void OnDragOver(object s, DragEventArgs e) { if (e.DataView.Contains(StandardDataFormats.StorageItems)) e.AcceptedOperation = DataPackageOperation.Copy; }
    private async void OnDrop(object s, DragEventArgs e)
    {
        if (!e.DataView.Contains(StandardDataFormats.StorageItems)) return;
        foreach (var f in (await e.DataView.GetStorageItemsAsync()).OfType<StorageFile>().Where(f => f.FileType.ToLowerInvariant() is ".yaml" or ".yml")) await AddFile(f.Path);
    }

    private void WelcomeLink_KeyDown(object s, KeyRoutedEventArgs e) { if (e.Key == Windows.System.VirtualKey.Enter) WelcomeImport_Click(s, e); }
    private async void WelcomeImport_Click(object s, RoutedEventArgs e)
    {
        if (WelcomeLink.Text.Trim().Length == 0 || !WelcomeImport.IsEnabled) return;
        WelcomeImport.IsEnabled = false;
        WelcomeError.Visibility = Visibility.Collapsed;
        try { await M.AddSubscription(WelcomeLink.Text); WelcomeLink.Text = ""; }
        catch (KiteException x) { WelcomeError.Text = x.Message; WelcomeError.Visibility = Visibility.Visible; }
        WelcomeImport.IsEnabled = true;
    }

    /// <summary>Development: the window as the compositor draws it (also when something covers it), as a PNG.</summary>
    public async Task<string> Snapshot(string file)
    {
        var target = new Microsoft.UI.Xaml.Media.Imaging.RenderTargetBitmap();
        await target.RenderAsync(Root);
        var pixels = await target.GetPixelsAsync();
        using var stream = new Windows.Storage.Streams.InMemoryRandomAccessStream();
        var enc = await Windows.Graphics.Imaging.BitmapEncoder.CreateAsync(Windows.Graphics.Imaging.BitmapEncoder.PngEncoderId, stream);
        var bytes = new byte[pixels.Length];
        using (var reader = Windows.Storage.Streams.DataReader.FromBuffer(pixels)) reader.ReadBytes(bytes);
        enc.SetPixelData(Windows.Graphics.Imaging.BitmapPixelFormat.Bgra8, Windows.Graphics.Imaging.BitmapAlphaMode.Premultiplied, (uint)target.PixelWidth, (uint)target.PixelHeight, 96, 96, bytes);
        await enc.FlushAsync();
        using var src = stream.AsStreamForRead();
        await using var dst = File.Create(file);
        await src.CopyToAsync(dst);
        return $"{target.PixelWidth}x{target.PixelHeight}";
    }

    [LibraryImport("user32")] private static partial uint GetDpiForWindow(nint hwnd);
    [LibraryImport("user32")] private static partial int SetForegroundWindow(nint hwnd);
    [LibraryImport("user32")] private static partial nint GetForegroundWindow();
}
