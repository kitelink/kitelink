# KiteLink Brand VI

<p>
  <img src="icon.svg" width="150" alt="App icon (Light · A3 Solar Sweep)"> &nbsp;
  <img src="icon-dark.svg" width="150" alt="App icon (Dark · B3 Graphite Spectrum)"> &nbsp;
  <img src="mark.svg" width="136" alt="Brand mark"> &nbsp;
  <img src="mark-mono-256.png" width="72" alt="Menu bar glyph, on">
  <img src="mark-mono-off-256.png" width="72" alt="Menu bar glyph, off">
</p>

## Idea

A kite is the simplest way to reach somewhere you cannot go yourself. The KiteLink mark (**Option G**) is a swept
swallowtail kite caught mid-climb — calm solid tile, luminous spectrum sail, unmistakable from a 16 px status bar
slot up to a 1024 px dock icon.

**Tagline:** Paste a link, pick a node, fly.

## Mark

A split-wing swallowtail kite pointing up and to the right, divided by a single curved spine channel.

- **Shape.** Two curved wings: an upper-left sail sweeping down into a concave bay and a forked swallowtail, paired
  with a lower-right wing separated by a clean diagonal spine gap that stays legible down to 14–16 px.
- **App Icon — Light (`A3 · Solar Sweep`).** Warm porcelain solid tile (`#FAF8F6`) carrying the four-stop spectrum
  swallowtail kite (`#00B8FF` → `#6A42FF` → `#EE3F98` → `#FFB02E`).
- **App Icon — Dark (`B3 · Graphite Spectrum`).** Matte graphite solid tile (`#1C1E26`) carrying the dark-calibrated
  luminous spectrum swallowtail kite (`#2CE4FF` → `#7E5CFF` → `#FF5CA8` → `#FFD257`).
- **App Icon — Windows.** The kite alone, no tile: Windows icons are free shapes that fill their square. Light stops;
  `windows/icons.py` makes the `.ico` files from `mark-512.png`.
- **Menu Bar / Status Bar Glyph.** Monochrome template: **On** uses the solid two-wing silhouette; **Off** uses a
  crisp single-spine outline (no diagonal slash).

`render.swift` is the source of truth: it draws every size from pure Bezier geometry and writes the Xcode asset
catalog, both Light (`A3`) and Dark (`B3`) PNGs/SVGs, and template glyphs.

```sh
swift brand/render.swift macos/KiteLink/Assets.xcassets brand
```

## Colour System (VI Theme Tokens)

See also [`brand/palette.json`](palette.json) for machine-readable tokens.

### Light Theme — A3 · Solar Sweep

| Token | Hex | Role |
|---|---|---|
| `light.tileBg` | `#FAF8F6` | Solid warm porcelain icon canvas |
| `light.tileBorder` | `rgba(28, 20, 18, 0.08)` | Subtle hairline icon rim |
| `light.kite.0` (Tail Cyan) | `#00B8FF` | Kite gradient `0%` (tail tip) |
| `light.kite.1` (Electric Violet) | `#6A42FF` | Kite gradient `32%` |
| `light.kite.2` (Vivid Rose) | `#EE3F98` | Kite gradient `68%` |
| `light.kite.3` (Solar Amber) | `#FFB02E` | Kite gradient `100%` (leading apex) |
| `light.accent` | `#6A42FF` | Primary accent fallback (light mode) |

### Dark Theme — B3 · Graphite Spectrum

| Token | Hex | Role |
|---|---|---|
| `dark.tileBg` | `#1C1E26` | Solid matte graphite icon canvas |
| `dark.tileBorder` | `rgba(255, 255, 255, 0.11)` | Subtle hairline icon rim |
| `dark.kite.0` (Luminous Cyan) | `#2CE4FF` | Kite gradient `0%` (tail tip) |
| `dark.kite.1` (Luminous Violet) | `#7E5CFF` | Kite gradient `34%` |
| `dark.kite.2` (Luminous Rose) | `#FF5CA8` | Kite gradient `70%` |
| `dark.kite.3` (Luminous Gold) | `#FFD257` | Kite gradient `100%` (leading apex) |
| `dark.accent` | `#7E5CFF` | Primary accent fallback (dark mode) |

In the apps, UI surfaces follow the OS appearance (macOS native, Omarchy active theme, Android Material You dynamic
colour). Latency and live health use semantic green / amber / red — status colours are never brand colours.

## Type

The system typeface on every platform (SF Pro on Apple platforms, Roboto on Android, theme font on Omarchy). The
wordmark is **KiteLink** — one word, capital K and L — in semibold with slightly tight tracking (−0.2 at 14 pt).
Numbers that change (latency, traffic, ports, IPs) and protocol tags are tabular/monospaced.

## Don'ts

- Don't mirror or rotate the swallowtail away from its upward-right climb.
- Don't close the diagonal spine gap in the solid mark or draw a double spine in the outline glyph.
- Don't add a slash across the menu bar glyph for the off state — use the outline variant instead.
- Don't swap the spectrum direction — cool cyan always anchors the tail (`0%`), warm amber/gold lifts the apex (`100%`).
