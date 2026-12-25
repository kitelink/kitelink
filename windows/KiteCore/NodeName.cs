using System.Globalization;
using System.Text;

namespace KiteCore;

/// <summary>
/// Reads a region out of a node name. Windows draws no flag emoji, so the region code stands in for the flag in its own
/// column and the rest of the name goes next to it.
/// </summary>
public sealed record NodeName(string Raw, string? Region, string Title)
{
    public static NodeName Parse(string raw)
    {
        var (region, title) = Flag(raw) ?? (ByKeyword(raw), raw);
        return new NodeName(raw, region, title.Trim());
    }

    /// <summary>One line for menus and subtitles.</summary>
    public string Display => Title.Length > 0 ? Title : Region ?? Raw;

    /// <summary>A regional-indicator pair anywhere in the name; only one that leads it is cut from the title.</summary>
    private static (string?, string)? Flag(string s)
    {
        var runes = s.EnumerateRunes().ToList();
        static bool Ri(Rune r) => r.Value is >= 0x1F1E6 and <= 0x1F1FF;
        for (var i = 0; i + 1 < runes.Count; i++)
        {
            if (!Ri(runes[i]) || !Ri(runes[i + 1])) continue;
            var code = $"{(char)(runes[i].Value - 0x1F1E6 + 'A')}{(char)(runes[i + 1].Value - 0x1F1E6 + 'A')}";
            if (runes.Take(i).Any(r => r.Value is not (' ' or '['))) return (code, s);
            var end = i + 2;
            if (end < runes.Count && runes[end].Value == ']') end++;
            return (code, string.Concat(runes.Skip(end)));
        }
        return null;
    }

    private static readonly (string Word, string Code)[] Keywords =
    [
        ("香港", "HK"), ("Hong Kong", "HK"), ("HongKong", "HK"), ("HK", "HK"), ("港", "HK"),
        ("台湾", "TW"), ("台灣", "TW"), ("Taiwan", "TW"), ("TW", "TW"), ("台", "TW"),
        ("日本", "JP"), ("Japan", "JP"), ("Tokyo", "JP"), ("Osaka", "JP"), ("JP", "JP"), ("日", "JP"),
        ("新加坡", "SG"), ("狮城", "SG"), ("Singapore", "SG"), ("SG", "SG"), ("新", "SG"),
        ("美国", "US"), ("美國", "US"), ("United States", "US"), ("USA", "US"), ("US", "US"), ("美", "US"),
        ("韩国", "KR"), ("韓國", "KR"), ("Korea", "KR"), ("Seoul", "KR"), ("KR", "KR"), ("韩", "KR"),
        ("英国", "GB"), ("英國", "GB"), ("United Kingdom", "GB"), ("London", "GB"), ("UK", "GB"),
        ("德国", "DE"), ("德國", "DE"), ("Germany", "DE"), ("Frankfurt", "DE"), ("DE", "DE"),
        ("法国", "FR"), ("法國", "FR"), ("France", "FR"), ("Paris", "FR"), ("FR", "FR"),
        ("加拿大", "CA"), ("Canada", "CA"), ("CA", "CA"),
        ("澳洲", "AU"), ("澳大利亚", "AU"), ("Australia", "AU"), ("Sydney", "AU"), ("AU", "AU"),
        ("荷兰", "NL"), ("Netherlands", "NL"), ("Amsterdam", "NL"), ("NL", "NL"),
        ("俄罗斯", "RU"), ("Russia", "RU"), ("Moscow", "RU"), ("RU", "RU"),
        ("印度", "IN"), ("India", "IN"), ("Mumbai", "IN"),
        ("巴西", "BR"), ("Brazil", "BR"), ("BR", "BR"),
        ("迪拜", "AE"), ("阿联酋", "AE"), ("Dubai", "AE"), ("UAE", "AE"), ("AE", "AE"),
        ("土耳其", "TR"), ("Turkey", "TR"), ("Türkiye", "TR"), ("TR", "TR"),
        ("阿根廷", "AR"), ("Argentina", "AR"), ("AR", "AR"),
        ("墨西哥", "MX"), ("Mexico", "MX"), ("MX", "MX"),
        ("智利", "CL"), ("Chile", "CL"), ("CL", "CL"),
        ("越南", "VN"), ("Vietnam", "VN"), ("VN", "VN"),
        ("泰国", "TH"), ("Thailand", "TH"), ("TH", "TH"),
        ("菲律宾", "PH"), ("Philippines", "PH"), ("PH", "PH"),
        ("马来西亚", "MY"), ("Malaysia", "MY"), ("MY", "MY"),
        ("印尼", "ID"), ("Indonesia", "ID"),
        ("瑞士", "CH"), ("Switzerland", "CH"), ("CH", "CH"),
        ("瑞典", "SE"), ("Sweden", "SE"), ("SE", "SE"),
        ("西班牙", "ES"), ("Spain", "ES"), ("ES", "ES"),
        ("意大利", "IT"), ("Italy", "IT"),
        ("波兰", "PL"), ("Poland", "PL"), ("PL", "PL"),
        ("爱尔兰", "IE"), ("Ireland", "IE"), ("IE", "IE"),
        ("南非", "ZA"), ("South Africa", "ZA"), ("ZA", "ZA"),
        ("以色列", "IL"), ("Israel", "IL"), ("IL", "IL"),
        ("芬兰", "FI"), ("Finland", "FI"), ("FI", "FI"),
        ("中国", "CN"), ("China", "CN"), ("CN", "CN"),
    ];

    private static readonly HashSet<string> Iso = BuildIso();
    private static HashSet<string> BuildIso()
    {
        var set = new HashSet<string>(Keywords.Select(k => k.Code));
        foreach (var c in CultureInfo.GetCultures(CultureTypes.SpecificCultures))
            try { if (new RegionInfo(c.Name).TwoLetterISORegionName is { Length: 2 } r && r.All(char.IsAsciiLetterUpper)) set.Add(r); } catch (ArgumentException) { }
        return set;
    }

    private static string? ByKeyword(string s)
    {
        // "ID-A", "IN 02": a name that opens with an upper-case ISO code and a separator.
        if (s.Length > 2 && char.IsAsciiLetterUpper(s[0]) && char.IsAsciiLetterUpper(s[1]) && !char.IsLetter(s[2]))
        {
            var lead = s[..2];
            if (lead == "UK") return "GB";
            if (Iso.Contains(lead)) return lead;
        }
        // Longer, more specific keywords first; two-letter codes only match as upper-case whole words.
        foreach (var (k, code) in Keywords)
            if (k[0] > 0x2E7F ? k.Length > 1 && s.Contains(k, StringComparison.Ordinal) : k.Length > 2 && s.Contains(k, StringComparison.OrdinalIgnoreCase)) return code;
        var words = new string([.. s.Select(c => char.IsLetterOrDigit(c) ? c : ' ')]).Split(' ');
        foreach (var (k, code) in Keywords)
            if (k.Length == 2 && k[0] < 0x80 && words.Contains(k)) return code;
        // Single-character Chinese abbreviations last, only when the name is short.
        if (new StringInfo(s).LengthInTextElements <= 6)
            foreach (var (k, code) in Keywords)
                if (k.Length == 1 && s.Contains(k[0])) return code;
        return null;
    }
}
