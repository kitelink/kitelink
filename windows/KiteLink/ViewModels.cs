using System.ComponentModel;
using KiteCore;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Text;
using Windows.UI.Text;

namespace KiteLink;

/// <summary>A row that keeps its identity while its values change, so a refresh never rebuilds the list.</summary>
public abstract class Row : INotifyPropertyChanged
{
    public event PropertyChangedEventHandler? PropertyChanged;
    protected void Changed() => PropertyChanged?.Invoke(this, new PropertyChangedEventArgs(null));

    protected static Brush Theme(string key) => (Brush)Application.Current.Resources[key];
    protected static Visibility Show(bool b) => b ? Visibility.Visible : Visibility.Collapsed;
}

public sealed partial class GroupRow : Row
{
    public string Name { get; set; } = "";
    public string Now { get; private set; } = "";
    public string Kind { get; private set; } = "";
    public Visibility KindVisible => Show(Kind.Length > 0);

    public void Set(ProxyInfo g)
    {
        var now = g.Now == null ? "" : NodeName.Parse(g.Now) is var n && n.Region != null && !n.Title.StartsWith(n.Region) ? $"{n.Region}  {n.Display}" : g.Now;
        var kind = g.IsAutomatic ? g.IsFixed ? "fixed" : g.TypeLabel : "";
        if (now == Now && kind == Kind) return;
        (Now, Kind) = (now, kind);
        Changed();
    }
}

public sealed partial class NodeRow : Row
{
    public string Name { get; set; } = "";
    public string Title { get; private set; } = "";
    public string Region { get; private set; } = "";
    public string Type { get; private set; } = "";
    public string Delay { get; private set; } = "—";
    public bool Selected { get; private set; }
    public bool Testing { get; private set; }
    private int? _ms;

    public FontWeight Weight => Selected ? FontWeights.SemiBold : FontWeights.Normal;
    public Visibility TickVisible => Show(Selected);
    public Visibility RegionVisible => Show(Region.Length > 0);
    public Visibility DelayVisible => Show(!Testing);
    public Brush Background => Theme(Selected ? "KiteSelected" : "CardBackgroundFillColorDefaultBrush");
    public Brush Stroke => Theme(Selected ? "KiteSelectedStroke" : "CardStrokeColorDefaultBrush");
    public Brush DelayBrush => Theme(_ms switch
    {
        null => "TextFillColorTertiaryBrush", <= 0 => "SystemFillColorCriticalBrush", < 250 => "SystemFillColorSuccessBrush",
        < 600 => "SystemFillColorCautionBrush", _ => "SystemFillColorCriticalBrush",
    });

    public void Set(ProxyInfo p, int? ms, bool selected, bool testing, bool force)
    {
        if (Title.Length == 0) { var n = NodeName.Parse(p.Name); Title = n.Display; Region = n.Region ?? ""; Type = p.TypeLabel; force = true; }
        if (!force && ms == _ms && selected == Selected && testing == Testing) return;
        (_ms, Selected, Testing) = (ms, selected, testing);
        Delay = ms switch { null => "—", <= 0 => "timeout", _ => $"{ms} ms" };
        Changed();
    }
}
