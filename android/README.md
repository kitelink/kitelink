# KiteLink for Android

Native **Jetpack Compose + Material 3 (Material You)** Android client for KiteLink (`arm64-v8a`, Android 10–17), adaptive across phones, foldables, large-screen tablets, and dual-screen landscape handhelds (e.g., Retroid Pocket Duo Lite / AYN Thor, supporting both upper 16:9 and lower 4:3 screens seamlessly without Activity recreation, plus `L1`/`R1` utility switching and `B` back navigation). Shares the exact `settings.json`, `profiles.json`, and Clash Verge Rev merge-override format with KiteLink macOS and Omarchy.

## Architecture

- **Domain-First Material 3 UI (`app/src/main/java/.../ui/`)** — Kotlin + Jetpack Compose with dynamic Monet color schemes (`dynamicDarkColorScheme` / `dynamicLightColorScheme`) and `NavigationSuiteScaffold` (Bottom Bar on phones, Navigation Rail on tablets) organizing the three peer utilities (**Proxy · Tailnet · AI Plans**), while scoping Proxy Profiles, Proxy Settings, and Console cleanly inside their domain's top bar.
- **Core & TUN Bridge (`app/src/main/java/.../core/`, `jni/kitelink_exec.c`)** — Runs unmodified stock `mihomo` (`android-arm64-v8`, fetched and SHA-256 verified by `tools/fetch-deps.sh`) via a 16KB page-aligned JNI helper (`libkitelink_exec.so`), bridged to Android `VpnService` via `hev-socks5-tunnel` with `mapdns` so domain-based rules (`DOMAIN-SUFFIX`, `GEOSITE`, `RULE-SET`) and both TCP & UDP/QUIC work cleanly without root.
- **Embedded Tailnet (`tsnet`)** — Native Tailscale / Headscale mesh powered by `mihomo`'s `type: tailscale` outbound and `tailscale://Tailscale` MagicDNS resolver inside the same `VpnService` tunnel (no dual-VPN conflict), supporting browser OAuth sign-in, Auth Keys, Headscale control URLs, subnet routes, exit nodes, and synced peer directory (`Devices`).
- **AI Plans (`Magpie` Gateway)** — Dedicated peer utility screen with its own scoped Gateway Settings (endpoint, API key, one-tap OpenAI `/v1` & Anthropic base URL copy, Tailnet desktop suggestions) and searchable pooled model grid.
- **Quick Settings Tile & Deep Links** — Native `TileService` for 1-tap VPN toggling from Quick Settings, per-app split tunneling (Bypass Apps), built-in YAML override editor validated with `mihomo -t`, and `clash://` / `clashmeta://` / `kitelink://` subscription links.

## Build & Install

Requirements: JDK 17+, Android SDK (API 35), Android NDK, Gradle 8.11+.

```sh
./android/tools/fetch-deps.sh          # fetches pinned mihomo + hev-socks5-tunnel (sha256-checked)
./android/tools/build.sh               # → android/.build/kitelink-android.apk
adb install -r android/.build/kitelink-android.apk
```

## Sync Desktop Configs to Phone / Tablet

Packages `~/.local/share/kitelink` (`settings.json`, `profiles.json`, `profiles/*.yaml`, `overrides/*.yaml`, geo databases, plus optional `tailscale status --json` peer metadata) into a single `sync.zip` and imports it atomically into KiteLink Android's private storage:

```sh
./android/tools/sync-config.sh
```
