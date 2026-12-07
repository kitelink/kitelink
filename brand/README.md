# KiteLink brand

<p><img src="icon.svg" width="160" alt="App icon"> &nbsp; <img src="mark.svg" width="160" alt="Mark"> &nbsp; <img src="mark-mono-256.png" width="80" alt="Menu bar glyph, on"> <img src="mark-mono-off-256.png" width="80" alt="Menu bar glyph, off"></p>

## Idea

A kite is the simplest way to reach somewhere you cannot go yourself. The KiteLink mark (**Option G**) is a swept
swallowtail kite caught mid-climb — light, directional, and unmistakable at 16 px in a status bar or 1024 px on a
desktop dock.

**Tagline:** Paste a link, pick a node, fly.

## Mark

A split-wing swallowtail kite pointing up and to the right, divided by a single curved spine channel.

- **Shape.** Two crisp curved wings: an upper-left sail sweeping down into a concave bay and a forked swallowtail,
  paired with a lower-right wing separated by a clean diagonal spine gap that stays legible down to 14–16 px.
- **App icon.** Pure white swallowtail silhouette set over a four-corner spectrum mesh squircle (warm gold top-left,
  vivid magenta top-right, electric violet bottom-left, sky cyan bottom-right) with a soft specular inner rim.
- **Brand lockup mark.** Standalone silhouette filled with an indigo → violet → magenta sweep (`#5846FF` → `#8C48FF`
  → `#FF52A8`).
- **Menu bar / bar glyph.** Monochrome template: **On** uses the solid two-wing silhouette; **Off** uses a crisp
  single-spine outline (no diagonal slash).

`render.swift` is the source of truth: it draws every size from pure Bezier geometry and writes the Xcode asset
catalog, the PNGs here, and both SVGs.

```sh
swift brand/render.swift macos/KiteLink/Assets.xcassets brand
```

## Colour

| | Hex | Use |
|---|---|---|
| Solar Gold | `#FFE63B` | app icon top-left corner |
| Vivid Magenta | `#FF2EA6` | app icon top-right corner |
| Electric Violet | `#6D35FF` | app icon bottom-left corner & mark base |
| Sky Cyan | `#00F0FF` | app icon bottom-right corner |
| Mark Sweep | `#5846FF` → `#8C48FF` → `#FF52A8` | standalone brand mark & panel lockup |
| Accent Violet | `#6D74F4` (light) · `#828AFC` (dark) | UI fallback accent (Android uses Material You dynamic colour) |

In the apps, everything except the accent follows the system appearance (light and dark). Latency uses semantic
green / amber / red — status colours are never brand colours.

## Type

The system typeface on every platform (SF Pro on Apple platforms, Roboto on Android, theme font on Omarchy). The
wordmark is **KiteLink** — one word, capital K and L — in semibold with slightly tight tracking (−0.2 at 14 pt).
Numbers that change (latency, traffic, ports, IPs) and protocol tags are tabular/monospaced.

## Don'ts

- Don't mirror or rotate the swallowtail away from its upward-right climb.
- Don't close the diagonal spine gap in the solid mark or draw a double spine in the outline glyph.
- Don't add a slash across the menu bar glyph for the off state — use the outline variant instead.
- Don't use the vibrant icon mesh background as a UI surface colour.
