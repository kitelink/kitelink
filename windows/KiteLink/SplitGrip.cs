using Microsoft.UI.Input;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;

namespace KiteLink;

/// <summary>The edge of the group list. Drag to resize; double-click for the default width.</summary>
public sealed partial class SplitGrip : Grid
{
    public const double Min = 150, Max = 380, Default = 220;
    public ColumnDefinition? Target { get; set; }
    public event Action<double>? Committed;
    private double _startX, _startWidth;

    public SplitGrip()
    {
        Background = new SolidColorBrush(Microsoft.UI.Colors.Transparent);
        ProtectedCursor = InputSystemCursor.Create(InputSystemCursorShape.SizeWestEast);
        PointerPressed += (_, e) => { if (CapturePointer(e.Pointer)) { _startX = X(e); _startWidth = Target!.Width.Value; } };
        PointerMoved += (_, e) => { if (PointerCaptures?.Count > 0) Target!.Width = new GridLength(Math.Clamp(_startWidth + X(e) - _startX, Min, Max)); };
        PointerReleased += (_, e) => { ReleasePointerCapture(e.Pointer); Committed?.Invoke(Target!.Width.Value); };
        DoubleTapped += (_, _) => { Target!.Width = new GridLength(Default); Committed?.Invoke(Default); };
    }

    private double X(Microsoft.UI.Xaml.Input.PointerRoutedEventArgs e) => e.GetCurrentPoint((UIElement)Parent).Position.X;
}
