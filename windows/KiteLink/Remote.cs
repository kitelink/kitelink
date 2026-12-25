using System.IO.Pipes;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using KiteCore;

namespace KiteLink;

/// <summary>The pipe between a second start and the running app: a JSON array of arguments in, one text reply out.</summary>
public static class Remote
{
    public static string Name(Store s) => "KiteLink-" + Convert.ToHexStringLower(SHA256.HashData(Encoding.UTF8.GetBytes(s.Root.ToLowerInvariant())))[..12];

    public static string Send(Store store, string[] args)
    {
        try
        {
            using var pipe = new NamedPipeClientStream(".", Name(store), PipeDirection.InOut);
            pipe.Connect(5000);
            pipe.Write(Encoding.UTF8.GetBytes(JsonSerializer.Serialize(args) + "\n"));
            using var r = new StreamReader(pipe, leaveOpen: true);
            return r.ReadToEnd().TrimEnd();
        }
        catch (Exception e) when (e is TimeoutException or IOException or UnauthorizedAccessException) { return $"error: {e.Message}"; }
    }

    public static async Task Serve(Store store, Func<string[], Task<string>> handle)
    {
        while (true)
        {
            try
            {
                await using var pipe = new NamedPipeServerStream(Name(store), PipeDirection.InOut, 1, PipeTransmissionMode.Byte, PipeOptions.Asynchronous);
                await pipe.WaitForConnectionAsync();
                using var r = new StreamReader(pipe, leaveOpen: true);
                if (await r.ReadLineAsync() is not { } line) continue;
                string reply;
                try { reply = await handle(JsonSerializer.Deserialize<string[]>(line) ?? []); }
                catch (Exception e) { reply = $"error: {e.Message}"; }
                await pipe.WriteAsync(Encoding.UTF8.GetBytes(reply + "\n"));
                pipe.WaitForPipeDrain();
            }
            catch (IOException) { await Task.Delay(200); }
        }
    }
}
