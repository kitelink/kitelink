using KiteCore;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;

namespace KiteLink;

/// <summary>The small forms. Each keeps itself open and says why when its action fails.</summary>
public static class Dialogs
{
    private static AppModel M => App.Model;
    private static ContentDialog? _open;

    /// <summary>WinUI allows one dialog at a time; a second request (another link, say) replaces the first.</summary>
    private static async Task<ContentDialogResult> Show(ContentDialog d, XamlRoot root)
    {
        _open?.Hide();
        d.XamlRoot = root;
        d.Style = (Style)Application.Current.Resources["DefaultContentDialogStyle"];
        d.DefaultButton = ContentDialogButton.Primary;
        _open = d;
        try { return await d.ShowAsync(); } finally { if (_open == d) _open = null; }
    }

    private static TextBlock Error() => new() { TextWrapping = TextWrapping.Wrap, FontSize = 12, Foreground = (Brush)Application.Current.Resources["SystemFillColorCriticalBrush"], Visibility = Visibility.Collapsed };
    private static TextBlock Note(string text) => new() { Text = text, TextWrapping = TextWrapping.Wrap, FontSize = 12, Foreground = (Brush)Application.Current.Resources["TextFillColorSecondaryBrush"] };
    private static StackPanel Form(params UIElement[] items) { var p = new StackPanel { Spacing = 12, MinWidth = 420 }; foreach (var i in items) p.Children.Add(i); return p; }

    /// <summary>Runs the primary button's work with the dialog held open; closes it when the work succeeds.</summary>
    private static void OnPrimary(ContentDialog d, TextBlock error, Func<Task> work) => d.PrimaryButtonClick += async (_, e) =>
    {
        var hold = e.GetDeferral();
        d.IsPrimaryButtonEnabled = false;
        error.Visibility = Visibility.Collapsed;
        try { await work(); }
        catch (Exception x) when (x is KiteException or IOException) { e.Cancel = true; error.Text = x.Message; error.Visibility = Visibility.Visible; }
        finally { d.IsPrimaryButtonEnabled = true; hold.Complete(); }
    };

    public static async Task Import(XamlRoot root, string link = "", string? name = null)
    {
        var url = new TextBox { Header = "Subscription link", Text = link, PlaceholderText = "https://…" };
        var title = new TextBox { Header = "Name", Text = name ?? "", PlaceholderText = "Taken from the provider when empty" };
        var error = Error();
        var d = new ContentDialog { Title = "Add subscription", PrimaryButtonText = "Import", CloseButtonText = "Cancel", Content = Form(url, title, error), IsPrimaryButtonEnabled = link.Length > 0 };
        url.TextChanged += (_, _) => d.IsPrimaryButtonEnabled = url.Text.Trim().Length > 0;
        OnPrimary(d, error, () => M.AddSubscription(url.Text, title.Text));
        await Show(d, root);
    }

    public static async Task Edit(XamlRoot root, Profile p)
    {
        var name = new TextBox { Header = "Name", Text = p.Name };
        var url = new TextBox { Header = "Link", Text = p.Url ?? "" };
        var hours = new NumberBox { Header = "Update every (hours)", Value = p.UpdateIntervalHours ?? 24, Minimum = 1, Maximum = 8760, SpinButtonPlacementMode = NumberBoxSpinButtonPlacementMode.Compact };
        var auto = new CheckBox { Content = "Update automatically", IsChecked = p.AutoUpdate };
        var through = new CheckBox { Content = "Fetch through the proxy", IsChecked = p.UpdateThroughProxy };
        var ua = new TextBox { Header = "User-Agent", Text = p.UserAgent ?? "", PlaceholderText = M.Settings.EffectiveUserAgent };
        var error = Error();
        var d = new ContentDialog { Title = "Edit profile", PrimaryButtonText = "Save", CloseButtonText = "Cancel", Content = p.IsRemote ? Form(name, url, hours, auto, through, ua, error) : Form(name, error) };
        OnPrimary(d, error, () =>
        {
            if (name.Text.Trim().Length == 0) throw new KiteException("Give the profile a name.");
            if (p.IsRemote && (!Uri.TryCreate(url.Text.Trim(), UriKind.Absolute, out var u) || u.Scheme is not ("http" or "https"))) throw new KiteException("That is not a link.");
            p.Name = name.Text.Trim();
            if (p.IsRemote)
            {
                p.Url = url.Text.Trim();
                p.UpdateIntervalHours = double.IsNaN(hours.Value) ? null : (int)hours.Value;
                p.AutoUpdate = auto.IsChecked == true;
                p.UpdateThroughProxy = through.IsChecked == true;
                p.UserAgent = ua.Text.Trim() is { Length: > 0 } t ? t : null;
            }
            M.Edited();
            return Task.CompletedTask;
        });
        await Show(d, root);
    }

    /// <summary>The YAML override of one profile, or the global one (null).</summary>
    public static async Task Override(XamlRoot root, Profile? p)
    {
        var text = new TextBox
        {
            Text = M.Store.Override(p?.Id).ReplaceLineEndings("\r"), AcceptsReturn = true, IsSpellCheckEnabled = false, FontFamily = (FontFamily)Application.Current.Resources["Mono"], FontSize = 12, Height = 260,
            PlaceholderText = "prepend-rules:\r  - DOMAIN-SUFFIX,example.com,DIRECT",
        };
        ScrollViewer.SetVerticalScrollBarVisibility(text, ScrollBarVisibility.Auto);
        var error = Error();
        var d = new ContentDialog
        {
            Title = p == null ? "Global override" : $"Override · {p.Name}", PrimaryButtonText = "Save & apply", CloseButtonText = "Cancel",
            Content = Form(Note("YAML merged on top of the profile. A top-level key replaces the profile's; prepend-rules, append-rules, prepend-proxies, append-proxies, prepend-proxy-groups and append-proxy-groups splice into those lists. Ports, the controller and the mode stay with KiteLink's settings."), text, error),
        };
        OnPrimary(d, error, () => M.SaveOverride(p?.Id, text.Text.ReplaceLineEndings("\n")));
        await Show(d, root);
    }

    public static async Task<bool> Confirm(XamlRoot root, string title, string text, string action) =>
        await Show(new ContentDialog { Title = title, Content = new TextBlock { Text = text, TextWrapping = TextWrapping.Wrap }, PrimaryButtonText = action, CloseButtonText = "Cancel" }, root) == ContentDialogResult.Primary;

    public static async Task Verge(XamlRoot root)
    {
        List<VergeImport.Item> items;
        try { items = VergeImport.Load(); } catch (Exception e) { M.Notify($"Cannot read Clash Verge Rev's profiles: {e.Message}", true); return; }
        var boxes = items.Select(i => { var dup = i.Url != null && M.Profiles.Any(p => p.Url == i.Url); return new CheckBox { Content = i.Name + (dup ? " (already added)" : ""), IsChecked = !dup, IsEnabled = !dup, Tag = i }; }).ToList();
        var error = Error();
        var form = Form(Note("Profiles found in Clash Verge Rev's data folder, with their node choices and rule edits. Nothing is changed over there."));
        foreach (var b in boxes) form.Children.Add(b);
        form.Children.Add(error);
        var d = new ContentDialog { Title = "Import from Clash Verge Rev", PrimaryButtonText = "Import", CloseButtonText = "Cancel", Content = form };
        OnPrimary(d, error, () => M.ImportFromVerge(boxes.Where(b => b is { IsEnabled: true, IsChecked: true }).Select(b => (VergeImport.Item)b.Tag)));
        await Show(d, root);
    }
}
