# KiteLink for Android

Native **Jetpack Compose + Material 3 (Material You)** Android client for KiteLink (`arm64-v8a`, Android 10–17), designed for both phones and foldables (such as Pixel Fold). Shares the exact `settings.json`, `profiles.json`, and Clash Verge Rev merge-override format with KiteLink macOS and Omarchy.

## Architecture

- **Native Material 3 UI (`app/src/main/java/.../ui/`)** — Kotlin + Jetpack Compose with dynamic Monet color schemes (`dynamicDarkColorScheme` / `dynamicLightColorScheme`), `NavigationSuiteScaffold` (Bottom Navigation Bar on compact screens, Navigation Rail + adaptive multi-column node grid on unfolded / tablet screens), `LargeTopAppBar`, `SingleChoiceSegmentedButtonRow`, `FilterChip`, `ModalBottomSheet`, and Pixel-style segmented `ListItem` settings.
- **Core & TUN Bridge (`app/src/main/java/.../core/`, `jni/kitelink_exec.c`)** — Runs unmodified stock `mihomo` (`android-arm64-v8`, fetched and SHA-256 verified by `tools/fetch-deps.sh`) via a 16KB page-aligned JNI helper (`libkitelink_exec.so`), bridged to Android `VpnService` via `hev-socks5-tunnel` with `mapdns` so domain-based rules (`DOMAIN-SUFFIX`, `GEOSITE`, `RULE-SET`) and both TCP & UDP/QUIC work cleanly without root.
- **Quick Settings Tile & Deep Links** — Native `TileService` for 1-tap VPN toggling from Quick Settings, per-app split tunneling (Bypass Apps), built-in YAML override editor validated with `mihomo -t`, and `clash://` / `clashmeta://` / `kitelink://` subscription links.

## Build & Install

Requirements: JDK 17+, Android SDK (API 35), Android NDK, Gradle 8.11+.

```sh
./android/tools/fetch-deps.sh          # fetches pinned mihomo + hev-socks5-tunnel (sha256-checked)
./android/tools/build.sh               # → android/.build/kitelink-android.apk
adb install -r android/.build/kitelink-android.apk
```

## Sync Desktop Configs to Phone

Packages `~/.local/share/kitelink` (`settings.json`, `profiles.json`, `profiles/*.yaml`, `overrides/*.yaml`, and geo databases) into a single `sync.zip` and imports it atomically into KiteLink Android's private storage:

```sh
./android/tools/sync-config.sh
```
