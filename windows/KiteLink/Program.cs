using System.Runtime.InteropServices;
using KiteCore;
using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml;

namespace KiteLink;

/// <summary>
/// One KiteLink per data folder. A second start hands its arguments to the first over a named pipe and prints the reply,
/// which is also how scripts drive the app: see <see cref="Commands"/>.
/// </summary>
public static partial class Program
{
    [STAThread]
    private static int Main(string[] args)
    {
        var store = new Store();
        // Global: a command sent over SSH comes from another session than the desktop's.
        Mutex? mutex = null;
        bool first;
        try { mutex = new Mutex(true, @"Global\" + Remote.Name(store), out first); } catch (UnauthorizedAccessException) { first = false; }
        if (!first)
        {
            AllowSetForegroundWindow(-1);
            var reply = Remote.Send(store, args.Length == 0 || args[0] == "--background" ? ["--show"] : args);
            Console.WriteLine(reply);
            return reply.StartsWith("error", StringComparison.Ordinal) ? 1 : 0;
        }
        if (args is ["--quit" or "--status", ..]) { Console.WriteLine("not running"); return args[0] == "--quit" ? 0 : 1; }
        AppDomain.CurrentDomain.UnhandledException += (_, e) => Log(store, e.ExceptionObject);
        WinRT.ComWrappersSupport.InitializeComWrappers();
        App? app = null;
        Application.Start(p =>
        {
            SynchronizationContext.SetSynchronizationContext(new DispatcherQueueSynchronizationContext(DispatcherQueue.GetForCurrentThread()));
            try { app = new App(store, args); } catch (Exception e) { Log(store, e); throw; }
        });
        GC.KeepAlive(app);
        GC.KeepAlive(mutex);
        return 0;
    }

    public static void Log(Store store, object? what)
    {
        try { File.AppendAllText(store.AppLog, $"{DateTime.Now:s} {what}\n"); } catch (IOException) { }
    }

    [LibraryImport("user32")] private static partial int AllowSetForegroundWindow(int process);
}
