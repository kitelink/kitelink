using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.RegularExpressions;

namespace KiteCore;

/// <summary>
/// The bundled mihomo, run as a child process in the data folder's core directory. It lives in a job object that dies
/// with this process, so a killed or crashed KiteLink never leaves a core holding the ports.
/// </summary>
public sealed partial class CoreProcess
{
    private Process? _process;
    private StreamWriter? _log;
    private readonly Lock _lock = new();
    private readonly List<string> _tail = [];

    /// <summary>The process ended without being asked to. Raised on a pool thread with the exit code.</summary>
    public event Action<int>? Exited;

    /// <summary>core\mihomo.exe next to the app; KITELINK_CORE overrides it (tests).</summary>
    public static string Binary => Environment.GetEnvironmentVariable("KITELINK_CORE") is { Length: > 0 } b ? b : Path.Combine(AppContext.BaseDirectory, "core", OperatingSystem.IsWindows() ? "mihomo.exe" : "mihomo");

    public bool IsRunning => _process is { HasExited: false };

    /// <summary>Error lines the core printed since it started, cleaned of the log prefix.</summary>
    public List<string> Errors { get { lock (_lock) return [.. _tail.Where(IsError).Select(Clean)]; } }
    public string LastLine { get { lock (_lock) return _tail.Count > 0 ? Clean(_tail[^1]) : ""; } }

    private static bool IsError(string s) => s.Contains("level=error") || s.Contains("level=fatal");
    private static string Clean(string s) => Prefix().Replace(s, "").Trim('"', ' ', '\r', '\n');
    [GeneratedRegex("time=\"[^\"]*\" level=\\w+ msg=")] private static partial Regex Prefix();

    private static ProcessStartInfo Info(string directory, params string[] args)
    {
        if (!File.Exists(Binary)) throw new KiteException("The core is missing from the app folder.");
        var i = new ProcessStartInfo(Binary)
        {
            WorkingDirectory = directory, CreateNoWindow = true, UseShellExecute = false,
            RedirectStandardOutput = true, RedirectStandardError = true,
            StandardOutputEncoding = Encoding.UTF8, StandardErrorEncoding = Encoding.UTF8,
        };
        foreach (var a in args) i.ArgumentList.Add(a);
        return i;
    }

    public void Start(string directory, string config, string log)
    {
        Stop();
        lock (_lock) { _tail.Clear(); _log = new StreamWriter(new FileStream(log, FileMode.Create, FileAccess.Write, FileShare.ReadWrite | FileShare.Delete)) { AutoFlush = true }; }
        var p = new Process { StartInfo = Info(directory, "-d", directory, "-f", config), EnableRaisingEvents = true };
        void Line(object _, DataReceivedEventArgs e)
        {
            if (e.Data == null) return;
            lock (_lock)
            {
                if (!ReferenceEquals(_process, p) && _process != null) return;
                _log?.WriteLine(e.Data);
                _tail.Add(e.Data);
                if (_tail.Count > 200) _tail.RemoveRange(0, _tail.Count - 200);
            }
        }
        p.OutputDataReceived += Line;
        p.ErrorDataReceived += Line;
        p.Exited += (_, _) => { if (ReferenceEquals(_process, p)) Exited?.Invoke(p.ExitCode); };
        _process = p;
        p.Start();
        if (OperatingSystem.IsWindows()) Job.Add(p);
        p.BeginOutputReadLine();
        p.BeginErrorReadLine();
    }

    public void Stop()
    {
        var p = _process;
        _process = null;
        if (p != null)
        {
            try { p.Kill(); p.WaitForExit(3000); } catch (InvalidOperationException) { /* never started or already gone */ }
            p.Dispose();
        }
        lock (_lock) { _log?.Dispose(); _log = null; }
    }

    /// <summary><c>mihomo -t</c>: parses a config without running it. Null when fine, else the complaint.</summary>
    public static async Task<string?> Check(string config, string directory)
    {
        using var p = Process.Start(Info(directory, "-d", directory, "-f", config, "-t"))!;
        var err = p.StandardError.ReadToEndAsync();
        var text = await p.StandardOutput.ReadToEndAsync() + await err;
        await p.WaitForExitAsync();
        if (p.ExitCode == 0) return null;
        var lines = text.Split('\n', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries);
        return Clean(lines.LastOrDefault(IsError) ?? lines.LastOrDefault() ?? $"exit code {p.ExitCode}");
    }

    private static partial class Job
    {
        private static readonly nint Handle = Create();

        public static void Add(Process p) { if (Handle != 0) AssignProcessToJobObject(Handle, p.Handle); }

        private static unsafe nint Create()
        {
            var job = CreateJobObjectW(0, 0);
            if (job == 0) return 0;
            // JOBOBJECT_EXTENDED_LIMIT_INFORMATION is 144 bytes on 64-bit; LimitFlags sits at offset 16.
            var info = stackalloc byte[144];
            new Span<byte>(info, 144).Clear();
            *(uint*)(info + 16) = 0x2000;  // JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE
            SetInformationJobObject(job, 9, info, 144);
            return job;
        }

        [LibraryImport("kernel32")] private static partial nint CreateJobObjectW(nint attributes, nint name);
        [LibraryImport("kernel32")] private static unsafe partial int SetInformationJobObject(nint job, int infoClass, byte* info, uint length);
        [LibraryImport("kernel32")] private static partial int AssignProcessToJobObject(nint job, nint process);
    }
}
