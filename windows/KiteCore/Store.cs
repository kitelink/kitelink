using System.Globalization;
using System.Text;
using System.Text.Encodings.Web;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace KiteCore;

/// <summary>
/// Where KiteLink keeps everything: %LOCALAPPDATA%\KiteLink, laid out like the other platforms.
/// <code>
/// settings.json  profiles.json  profiles\&lt;id&gt;.yaml  overrides\global.yaml  overrides\&lt;id&gt;.yaml
/// core\  (config.yaml, cache.db, geo data)   logs\core.log   system-proxy-before.json (only while System Proxy is on)
/// </code>
/// KITELINK_HOME points at another folder (development, tests).
/// </summary>
public sealed class Store
{
    public string Root { get; }

    public Store(string? root = null)
    {
        var home = Environment.GetEnvironmentVariable("KITELINK_HOME");
        Root = root ?? (string.IsNullOrEmpty(home) ? Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "KiteLink") : home);
        foreach (var d in new[] { "profiles", "overrides", "core", "logs" }) Directory.CreateDirectory(Path.Combine(Root, d));
    }

    public string SettingsFile => Path.Combine(Root, "settings.json");
    public string ProfilesFile => Path.Combine(Root, "profiles.json");
    public string CoreDirectory => Path.Combine(Root, "core");
    public string RuntimeConfig => Path.Combine(CoreDirectory, "config.yaml");
    public string CoreLog => Path.Combine(Root, "logs", "core.log");
    public string AppLog => Path.Combine(Root, "logs", "app.log");
    public string ProxyBackup => Path.Combine(Root, "system-proxy-before.json");
    public string ProfileFile(string id) => Path.Combine(Root, "profiles", id + ".yaml");
    public string OverrideFile(string? id) => Path.Combine(Root, "overrides", (id ?? "global") + ".yaml");

    public static readonly JsonSerializerOptions Json = new()
    {
        WriteIndented = true,
        Encoder = JavaScriptEncoder.UnsafeRelaxedJsonEscaping,
        DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull,
        Converters = { new Iso8601() },
    };

    public AppSettings LoadSettings() => Load<AppSettings>(SettingsFile) ?? new AppSettings();
    public void Save(AppSettings s) => WriteAtomic(SettingsFile, JsonSerializer.Serialize(s, Json));
    public List<Profile> LoadProfiles() => Load<List<Profile>>(ProfilesFile) ?? [];
    public void Save(List<Profile> p) => WriteAtomic(ProfilesFile, JsonSerializer.Serialize(p, Json));

    public string? ProfileYaml(string id) => ReadOrNull(ProfileFile(id));
    public void WriteProfileYaml(string id, string text) => WriteAtomic(ProfileFile(id), text);
    public void RemoveProfileFiles(string id) { File.Delete(ProfileFile(id)); File.Delete(OverrideFile(id)); }

    public string Override(string? id) => ReadOrNull(OverrideFile(id)) ?? "";
    public void WriteOverride(string? id, string text)
    {
        if (string.IsNullOrWhiteSpace(text)) File.Delete(OverrideFile(id));
        else WriteAtomic(OverrideFile(id), text);
    }

    private static string? ReadOrNull(string f) => File.Exists(f) ? File.ReadAllText(f) : null;

    /// <summary>An unreadable file is set aside, not overwritten: the next save would otherwise lose it.</summary>
    private static T? Load<T>(string file) where T : class
    {
        if (!File.Exists(file)) return null;
        try { return JsonSerializer.Deserialize<T>(File.ReadAllText(file), Json); }
        catch (JsonException) { File.Copy(file, file + ".unreadable", true); return null; }
    }

    public static void WriteAtomic(string file, string text)
    {
        var tmp = file + ".tmp";
        File.WriteAllText(tmp, text, new UTF8Encoding(false));
        File.Move(tmp, file, true);
    }

    /// <summary>Whole seconds and a Z: Swift's .iso8601 strategy on macOS refuses fractions.</summary>
    private sealed class Iso8601 : JsonConverter<DateTimeOffset>
    {
        public override DateTimeOffset Read(ref Utf8JsonReader r, Type t, JsonSerializerOptions o) =>
            DateTimeOffset.Parse(r.GetString()!, CultureInfo.InvariantCulture, DateTimeStyles.AssumeUniversal | DateTimeStyles.AdjustToUniversal);
        public override void Write(Utf8JsonWriter w, DateTimeOffset v, JsonSerializerOptions o) =>
            w.WriteStringValue(v.UtcDateTime.ToString("yyyy-MM-dd'T'HH:mm:ss'Z'", CultureInfo.InvariantCulture));
    }
}
