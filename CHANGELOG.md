# Changelog

## Unreleased

- New mark: the whole kite with its spars and a ring where they cross (the node), replacing the two-piece sail;
  new app icon, menu bar glyph and in-app mark
- Larger menu bar glyph, about the size of its neighbours
- Windows: a native app (WinUI 3, .NET 10) with the same profiles, overrides and settings files as macOS; taskbar
  corner menu, system proxy that restores the previous settings, import from Clash Verge Rev, a command line that
  drives the running app, and a per-user installer script

## 0.1.0 — macOS

First version: the macOS app.

- Import a subscription by link, `clash://` link, file or drag and drop; import everything from Clash Verge Rev
- Groups and nodes with flags, protocol and latency; automatic and manual latency tests; filter and sort
- Menu bar: system proxy switch, mode, nodes per group, profile switch, shell proxy command
- System proxy that restores the previous settings; clean-up of a core left by a killed run
- Subscription auto-update, quota and expiry; per-profile User-Agent, interval and fetch-through-proxy
- Overrides (global and per profile) in the Clash Verge Rev merge format, validated with `mihomo -t`
- Console with live logs and connections
- Nodes as a grid of cards: two columns in the smallest window (700 × 518), more as it widens
- Resizable group list that remembers its width
- A designed first screen: paste a link, or import from Clash Verge Rev or a file
- Brand: the kite's sail in the Dawn palette
- Signed with a Developer ID and notarized
- Bundles mihomo v1.19.34
