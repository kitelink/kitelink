using System.Runtime.InteropServices;
using KiteCore;
using Microsoft.Win32;

namespace KiteLink;

/// <summary>
/// The notification-area icon and its menu, on plain Win32: a hidden top-level window (it must also hear
/// WM_ENDSESSION), Shell_NotifyIcon and a popup menu. Status, the switch, the mode and the nodes are all in the menu.
/// </summary>
public sealed unsafe partial class TrayIcon : IDisposable
{
    private const uint Callback = 0x8001, WmEndSession = 0x16, WmSettingChange = 0x1A, WmDpiChanged = 0x2E0;
    private static TrayIcon? _self;
    private readonly AppModel _m;
    private readonly nint _hwnd;
    private readonly uint _taskbarCreated = RegisterWindowMessageW("TaskbarCreated");
    private nint _icon;
    private string _shown = "";
    private bool _menuOpen;

    public TrayIcon(AppModel model)
    {
        _self = this;
        _m = model;
        // Follow the system theme for the menu, as Explorer's own menus do (undocumented, ignored where absent).
        try { SetPreferredAppMode(1); } catch (EntryPointNotFoundException) { }
        fixed (char* name = "KiteLinkTray")
        {
            var c = new WndClass { Proc = &Proc, Instance = GetModuleHandleW(0), Name = name };
            RegisterClassW(&c);
            _hwnd = CreateWindowExW(0, name, name, 0, 0, 0, 0, 0, 0, 0, c.Instance, 0);
        }
        Update(true);
        _m.Changed += w => { if ((w & (AppModel.What.State | AppModel.What.Proxies | AppModel.What.Settings)) != 0) Update(); };
    }

    public void Dispose() { var d = Data(0); Shell_NotifyIconW(2, &d); }

    private NotifyIconData Data(uint flags) => new() { Size = (uint)sizeof(NotifyIconData), Hwnd = _hwnd, Id = 1, Flags = flags, CallbackMessage = Callback, Icon = _icon, Version = 4 };

    private void Update(bool add = false)
    {
        var on = _m.Settings.SystemProxy && _m.State == CoreState.Running;
        using var k = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize");
        var file = $"tray-{(on ? "on" : "off")}-{(k?.GetValue("SystemUsesLightTheme") is 1 ? "light" : "dark")}.ico";
        var tip = $"KiteLink — {(on ? "System Proxy on" : "System Proxy off")}\n{_m.StatusLine}";
        if (tip.Length > 127) tip = tip[..127];
        if (!add && _shown == file + tip) return;
        _shown = file + tip;
        var old = _icon;
        var size = GetSystemMetricsForDpi(49, GetDpiForSystem());
        _icon = LoadImageW(0, Path.Combine(AppContext.BaseDirectory, "Assets", file), 1, size, size, 0x10);
        var d = Data(1 | 2 | 4 | 0x80);
        tip.AsSpan().CopyTo(new Span<char>(d.Tip, 127));
        if (add) { Shell_NotifyIconW(0, &d); Shell_NotifyIconW(4, &d); } else Shell_NotifyIconW(1, &d);
        if (old != 0) DestroyIcon(old);
    }

    [UnmanagedCallersOnly]
    private static nint Proc(nint hwnd, uint msg, nint w, nint l)
    {
        try
        {
            if (_self is { } t)
            {
                if (msg == Callback)
                {
                    switch ((uint)(l & 0xFFFF))
                    {
                        case 0x400 or 0x401: App.Window.Toggle(); break;              // click, or Enter from the keyboard
                        case 0x7B: _ = t.ShowMenu((short)(w & 0xFFFF), (short)((w >> 16) & 0xFFFF)); break;
                    }
                    return 0;
                }
                if (msg == WmEndSession && w != 0) t._m.Shutdown();                   // signing out or shutting down
                if (msg == t._taskbarCreated || msg == WmDpiChanged) t.Update(true);  // Explorer restarted
                if (msg == WmSettingChange) t.Update();
            }
        }
        catch (Exception e) { Program.Log(App.Model.Store, e); }
        return DefWindowProcW(hwnd, msg, w, l);
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct WndClass { public uint Style; public delegate* unmanaged<nint, uint, nint, nint, nint> Proc; public int ClsExtra, WndExtra; public nint Instance, Icon, Cursor, Background; public char* Menu; public char* Name; }
    [StructLayout(LayoutKind.Sequential)]
    private struct NotifyIconData
    {
        public uint Size; public nint Hwnd; public uint Id, Flags, CallbackMessage; public nint Icon; public fixed char Tip[128];
        public uint State, StateMask; public fixed char Info[256]; public uint Version; public fixed char InfoTitle[64]; public uint InfoFlags; public Guid Item; public nint BalloonIcon;
    }

    [LibraryImport("shell32")] private static partial int Shell_NotifyIconW(uint message, NotifyIconData* data);
    [LibraryImport("user32")] private static partial ushort RegisterClassW(WndClass* c);
    [LibraryImport("user32")] private static partial nint CreateWindowExW(uint ex, char* cls, char* name, uint style, int x, int y, int w, int h, nint parent, nint menu, nint instance, nint param);
    [LibraryImport("user32")] private static partial nint DefWindowProcW(nint hwnd, uint msg, nint w, nint l);
    [LibraryImport("user32", StringMarshalling = StringMarshalling.Utf16)] private static partial uint RegisterWindowMessageW(string name);
    [LibraryImport("user32", StringMarshalling = StringMarshalling.Utf16)] private static partial nint LoadImageW(nint instance, string name, uint type, int w, int h, uint flags);
    [LibraryImport("user32")] private static partial int DestroyIcon(nint icon);
    [LibraryImport("user32")] private static partial int GetSystemMetricsForDpi(int index, uint dpi);
    [LibraryImport("user32")] private static partial uint GetDpiForSystem();
    [LibraryImport("user32")] private static partial nint CreatePopupMenu();
    [LibraryImport("user32")] private static partial int DestroyMenu(nint menu);
    [LibraryImport("user32", StringMarshalling = StringMarshalling.Utf16)] private static partial int AppendMenuW(nint menu, uint flags, nint id, string? text);
    [LibraryImport("user32")] private static partial int TrackPopupMenuEx(nint menu, uint flags, int x, int y, nint hwnd, nint parameters);
    [LibraryImport("user32")] private static partial int SetForegroundWindow(nint hwnd);
    [LibraryImport("kernel32")] private static partial nint GetModuleHandleW(nint name);
    [LibraryImport("uxtheme", EntryPoint = "#135")] private static partial int SetPreferredAppMode(int mode);
}

// An await cannot sit in an unsafe context, so the menu is its own part.
public sealed partial class TrayIcon
{
    private async Task ShowMenu(int x, int y)
    {
        if (_menuOpen) return;
        _menuOpen = true;
        try
        {
            await _m.RefreshProxies();
            var actions = new List<Action>();
            var menu = CreatePopupMenu();
            void Item(nint to, string text, Action? run, bool check = false)
            {
                if (run != null) actions.Add(run);
                AppendMenuW(to, (run == null ? 1u | 2u : 0) | (check ? 8u : 0), run == null ? 0 : actions.Count, text.Replace("&", "&&"));
            }
            void Line(nint to) => AppendMenuW(to, 0x800, 0, null);

            Item(menu, _m.StatusLine, null);
            Item(menu, "System Proxy", () => _ = _m.SetSystemProxy(!_m.Settings.SystemProxy), _m.Settings.SystemProxy);
            Line(menu);
            foreach (var mode in new[] { "rule", "global", "direct" }) Item(menu, char.ToUpperInvariant(mode[0]) + mode[1..], () => _ = _m.SetMode(mode), _m.Settings.Core.Mode == mode);
            if (_m.Groups.Count > 0) Line(menu);
            foreach (var g in _m.Groups.Take(12))
            {
                var sub = CreatePopupMenu();
                foreach (var n in _m.Nodes(g))
                {
                    var delay = n.LastDelay is { } d ? d > 0 ? $"\t{d} ms" : "\ttimeout" : "";
                    Item(sub, NodeName.Parse(n.Name).Display + delay, () => _ = _m.Select(g.Name, n.Name), g.Now == n.Name);
                }
                Line(sub);
                Item(sub, "Test Latency", () => _ = _m.TestGroup(g.Name));
                AppendMenuW(menu, 0x10, sub, (g.Name + (g.Now != null ? $" — {NodeName.Parse(g.Now).Display}" : "")).Replace("&", "&&"));
            }
            if (_m.Profiles.Count > 1)
            {
                var sub = CreatePopupMenu();
                foreach (var p in _m.Profiles) Item(sub, p.Name, () => _ = _m.Activate(p.Id), p.Id == _m.Settings.ActiveProfileId);
                Line(menu);
                AppendMenuW(menu, 0x10, sub, $"Profile — {_m.ActiveProfile?.Name}".Replace("&", "&&"));
            }
            Line(menu);
            Item(menu, "Copy Shell Proxy Command", () => App.Window.CopyShellCommand());
            Item(menu, "Open KiteLink", () => App.Window.Reveal());
            Item(menu, "Settings", () => { App.Window.Reveal(); App.Window.Open("settings"); });
            Line(menu);
            Item(menu, "Quit KiteLink", () => ((App)Microsoft.UI.Xaml.Application.Current).Quit());

            SetForegroundWindow(_hwnd);  // or the menu stays when the user clicks elsewhere
            var picked = TrackPopupMenuEx(menu, 0x100 | 0x2, x, y, _hwnd, 0);
            DestroyMenu(menu);
            if (picked > 0) actions[picked - 1]();
        }
        finally { _menuOpen = false; }
    }
}
