using System.Net;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Text.Json;

namespace KiteCore;

/// <summary>
/// The Windows system proxy (WinINet, what Settings › Network › Proxy shows; per user, no elevation). What was there
/// before is saved when the proxy goes on and put back when it goes off, and settings that are not ours are never touched.
/// </summary>
public static unsafe partial class SystemProxy
{
    public sealed record State(uint Flags, string? Server, string? Bypass, string? AutoConfigUrl);

    private const uint Direct = 1, Proxy = 2;
    private static readonly Lock Gate = new();

    private static string Server(int port) => $"127.0.0.1:{port}";
    private static bool IsOurs(State s, int port) => (s.Flags & Proxy) != 0 && s.Server == Server(port);
    public static bool IsEnabled(int port) => IsOurs(Read(), port);

    public static void Enable(int port, string bypass, string backup)
    {
        lock (Gate)
        {
            // Keep the first snapshot: switching on twice must not save our own settings as "before".
            var now = Read();
            if (!File.Exists(backup) && !IsOurs(now, port)) Store.WriteAtomic(backup, JsonSerializer.Serialize(now));
            Write(new State(Direct | Proxy, Server(port), WinInetBypass(bypass), null));
        }
    }

    /// <summary>
    /// Puts back what <see cref="Enable"/> saved, unless someone else has changed the proxy since: then it is theirs.
    /// Without a saved state only a proxy still pointing at our own port is switched off.
    /// </summary>
    public static void Disable(string backup, int port)
    {
        lock (Gate)
        {
            State? before = null;
            try { if (File.Exists(backup)) before = JsonSerializer.Deserialize<State>(File.ReadAllText(backup)); } catch (JsonException) { }
            if (IsOurs(Read(), port)) Write(before ?? new State(Direct, null, null, null));
            File.Delete(backup);
        }
    }

    /// <summary>WinINet matches host names with wildcards and knows no CIDR: 172.16.0.0/12 becomes 172.16.* … 172.31.*.</summary>
    public static string WinInetBypass(string bypass)
    {
        var result = new List<string>();
        foreach (var item in bypass.Split([',', ';', '\n', '\r', ' '], StringSplitOptions.RemoveEmptyEntries))
        {
            var slash = item.IndexOf('/');
            if (slash < 0) { result.Add(item); continue; }
            if (!IPAddress.TryParse(item[..slash], out var ip) || ip.AddressFamily != AddressFamily.InterNetwork || !int.TryParse(item[(slash + 1)..], out var bits) || bits is < 1 or > 32) continue;
            var b = ip.GetAddressBytes();
            if (bits == 32) { result.Add(ip.ToString()); continue; }
            var octet = (bits - 1) / 8;                       // the last octet the prefix reaches into
            var count = 1 << (8 * (octet + 1) - bits);        // how many values of it the prefix covers
            var first = b[octet] & ~(count - 1);
            var lead = string.Concat(b.Take(octet).Select(x => $"{x}."));
            for (var i = 0; i < count; i++) result.Add(octet == 3 ? $"{lead}{first + i}" : $"{lead}{first + i}.*");
        }
        return string.Join(';', result.Distinct());
    }

    [StructLayout(LayoutKind.Sequential)] private struct Option { public uint Id; public nint Value; }
    [StructLayout(LayoutKind.Sequential)] private struct OptionList { public uint Size; public nint Connection; public uint Count; public uint Error; public Option* Options; }

    private const int PerConnection = 75, SettingsChanged = 39, Refresh = 37;
    private const uint Flags = 1, ServerId = 2, BypassId = 3, AutoConfig = 4, FlagsUi = 10;

    public static State Read()
    {
        var o = stackalloc Option[4];
        // FLAGS_UI is what the Settings app shows; plain FLAGS may omit a proxy that is configured but not usable now.
        foreach (var flags in new[] { FlagsUi, Flags })
        {
            o[0] = new Option { Id = flags }; o[1] = new Option { Id = ServerId }; o[2] = new Option { Id = BypassId }; o[3] = new Option { Id = AutoConfig };
            var list = new OptionList { Size = (uint)sizeof(OptionList), Count = 4, Options = o };
            var size = list.Size;
            if (InternetQueryOptionW(0, PerConnection, &list, &size) != 0)
                return new State((uint)o[0].Value, Take(o[1].Value), Take(o[2].Value), Take(o[3].Value));
        }
        throw new KiteException($"Cannot read the system proxy (error {Marshal.GetLastPInvokeError()}).");
    }

    private static string? Take(nint p)
    {
        if (p == 0) return null;
        var s = Marshal.PtrToStringUni(p);
        GlobalFree(p);
        return string.IsNullOrEmpty(s) ? null : s;
    }

    private static void Write(State s)
    {
        fixed (char* server = s.Server ?? "", bypass = s.Bypass ?? "", auto = s.AutoConfigUrl ?? "")
        {
            var o = stackalloc Option[4];
            o[0] = new Option { Id = Flags, Value = (nint)s.Flags }; o[1] = new Option { Id = ServerId, Value = (nint)server };
            o[2] = new Option { Id = BypassId, Value = (nint)bypass }; o[3] = new Option { Id = AutoConfig, Value = (nint)auto };
            var list = new OptionList { Size = (uint)sizeof(OptionList), Count = 4, Options = o };
            if (InternetSetOptionW(0, PerConnection, &list, list.Size) == 0) throw new KiteException($"Windows refused the proxy settings (error {Marshal.GetLastPInvokeError()}).");
        }
        InternetSetOptionW(0, SettingsChanged, null, 0);
        InternetSetOptionW(0, Refresh, null, 0);
    }

    [LibraryImport("wininet", SetLastError = true)] private static partial int InternetQueryOptionW(nint handle, int option, void* buffer, uint* length);
    [LibraryImport("wininet", SetLastError = true)] private static partial int InternetSetOptionW(nint handle, int option, void* buffer, uint length);
    [LibraryImport("kernel32")] private static partial nint GlobalFree(nint p);
}
