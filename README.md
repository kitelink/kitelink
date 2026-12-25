<p align="center"><img src="brand/icon.svg" width="128" alt="KiteLink"></p>
<h1 align="center">KiteLink</h1>
<p align="center">A native proxy client for Clash / mihomo profiles.<br><b>Paste a link, pick a node, fly.</b></p>

<p align="center"><img src="docs/images/main.png" width="760" alt="KiteLink on macOS: groups on the left, a grid of nodes with latency on the right"></p>

KiteLink is a small, native front end for the [mihomo](https://github.com/MetaCubeX/mihomo) core. It reads the same
subscriptions and profiles as Clash Verge Rev, and is built around the two things most people actually do with a
proxy client: **import a subscription** and **choose a node**. Everything else stays out of the way until you look
for it.

- **macOS** — SwiftUI (`macos/`), Apple silicon, macOS 14+
- **Omarchy (Linux)** — native Omarchy 4.0 Quickshell bar widget, popup panel & systemd core controller (`omarchy/`)
- **Android** — native Jetpack Compose + Material 3 (Material You) app with `VpnService` + Quick Settings Tile, adaptive for phones, foldables, and tablets, with built-in **Tailnet (Tailscale)** and **AI Plans (Magpie)** support (`android/`)
- **Windows** — WinUI 3 on .NET 10 (`windows/`), Windows 11, x64
- **iOS** — planned as a native app in this same repository, sharing the profile format,
  the override format and the design

## Screenshots

### macOS

<p align="center">
  <img src="docs/images/main.png" width="49%" alt="KiteLink macOS nodes view">
  <img src="docs/images/profiles.png" width="49%" alt="KiteLink macOS profiles sheet">
</p>

### Omarchy (Linux) & Android

<p align="center">
  <img src="docs/images/omarchy.png" height="440" alt="KiteLink Omarchy 4.0 Quickshell panel">
  &nbsp;&nbsp;
  <img src="docs/images/android-nodes.png" height="440" alt="KiteLink Android Material 3 nodes screen">
  &nbsp;&nbsp;
  <img src="docs/images/android-settings.png" height="440" alt="KiteLink Android Material 3 settings screen">
</p>

## What it does

| | |
|---|---|
| **One step to a working proxy** | Paste a subscription link (or open a `clash://install-config?url=…` link, or drop a `.yaml` file) and the node list is on screen about a second later. |
| **Bring your setup** | *Import from Clash Verge Rev* copies its subscriptions, usage and node choices in one click, offline, without changing anything over there. Desktop configs also sync directly to Android via `./android/tools/sync-config.sh`. |
| **Nodes at a glance** | Groups and nodes as a grid with flag, protocol and latency — adapting cleanly across macOS windows, the Omarchy popup panel, and Android phone / foldable screens. Latency is tested automatically the first time a group is shown; click or tap a node to use it. |
| **Lives where the OS expects it** | Menu bar icon on macOS, Quickshell bar widget on Omarchy, and Quick Settings tile + ongoing notification on Android. |
| **Polite system proxy & full-device VPN** | On macOS and Omarchy, switching System Proxy off restores whatever proxy settings were there before. On Android, KiteLink runs a non-root `VpnService` tunnel (`hev-socks5-tunnel` + `mapdns` -> `mihomo`) with per-app split tunneling. |
| **Subscriptions that keep themselves fresh** | Honours `profile-update-interval`, shows quota and expiry from `subscription-userinfo`, opens the provider's panel from `profile-web-page-url`. |
| **Built-in Tailnet (Tailscale)** | On Android, runs Tailscale natively inside mihomo's embedded `tsnet` outbound (`type: tailscale` + MagicDNS `tailscale://Tailscale`) so your public proxy and private Tailnet run simultaneously inside one `VpnService` with zero dual-VPN conflict. |
| **AI Plans ready (Magpie)** | Dedicated *AI Plans* tab to connect a local or Tailnet-hosted [Magpie](https://github.com/yetone/magpie) gateway (`*.ts.net:3425`), copy OpenAI/Anthropic base URLs, and browse pooled LLM coding-plan models cleanly alongside *Proxy* and *Tailnet*. |
| **Every mihomo protocol** | The bundled core is stock mihomo: Shadowsocks, VMess, VLESS, Trojan, Hysteria 2, TUIC, AnyTLS, Mieru, WireGuard… and select / url-test / fallback / load-balance groups. |

## When you want more

The simple path does not take the advanced one away.

- **Overrides** — a YAML file merged on top of a profile, per profile or global. It uses the Clash Verge Rev *Merge*
  convention, so an existing file drops in: a top-level key replaces the profile's, and `prepend-rules`,
  `append-rules`, `prepend-proxies`, `append-proxies`, `prepend-proxy-groups`, `append-proxy-groups` splice into those
  lists. The result is checked with `mihomo -t` before it is applied.

  ```yaml
  prepend-rules:
    - DOMAIN-SUFFIX,example.com,DIRECT
  dns:
    enable: true
    enhanced-mode: fake-ip
  ```
- **Settings** — mixed port, LAN access, controller port, bypass list / per-app bypass (Android), log level, IPv6, latency test URL,
  subscription User-Agent (global or per profile), fetch-through-proxy per profile.
- **Console** — live core logs and the active connection table on every platform.
- **Shell** — click the port in the desktop footer (or *Copy Shell Proxy Command* in the menu bar) for the
  `export https_proxy=…` line.
- **The files are yours** — everything is plain files (`~/Library/Application Support/KiteLink/` on macOS, `~/.local/share/kitelink/` on Linux, `%LOCALAPPDATA%\KiteLink\` on Windows, private app files on Android; see [docs/DESIGN.md](docs/DESIGN.md)); the generated `core/config.yaml` is exactly what mihomo runs.

## Download

[**KiteLink 0.1.0 for macOS**](https://github.com/kitelink/kitelink/releases/latest) — Apple silicon, macOS 14 or
later. Signed with a Developer ID and notarized by Apple: open the dmg, drag KiteLink to Applications, open it.

## Build

### macOS

```sh
brew install xcodegen
./core/fetch.sh darwin-arm64 macos/build/core   # the pinned mihomo + geo data, sha256-checked
./macos/build.sh                                # → macos/build/KiteLink.app  (./macos/build.sh release for Release)
open macos/build/KiteLink.app
```

`./macos/package.sh` makes `dist/KiteLink-<version>-macos-arm64.dmg`, ad-hoc signed for local use. With
`KITELINK_SIGN_IDENTITY` (a Developer ID Application identity) and `KITELINK_NOTARY_PROFILE` (a `notarytool`
keychain profile) it signs with the hardened runtime, notarizes and staples both the app and the dmg — that is how
releases are made.

Tests for the shared Swift logic: `cd packages/KiteKit && swift test`.

### Omarchy (Linux)

```sh
./omarchy/install.sh
sudo ~/.local/bin/kitelink-setup-browser-proxy   # optional: live Chromium/Chrome proxy switching
```

### Android

```sh
./android/tools/fetch-deps.sh                    # fetches pinned mihomo-android-arm64-v8 + hev-socks5-tunnel (sha256-checked)
./android/tools/build.sh                         # → android/.build/kitelink-android.apk
adb install -r android/.build/kitelink-android.apk
./android/tools/sync-config.sh                   # optional: sync desktop ~/.local/share/kitelink configs to phone
```

### Windows

```powershell
.\windows\build.ps1                              # needs the .NET 10 SDK; → dist\KiteLink-<version>-windows-amd64.zip
```

The zip is self-contained. Unpack it and run `powershell -ExecutionPolicy Bypass -File install.ps1`: it installs for the
current user, without elevation, and adds the Start menu entry and the `clash://` links (`-Uninstall` removes them again).
The app is not code-signed yet, so Smart App Control may block it where that is switched on.

A running KiteLink also takes commands, over SSH too: `KiteLink.exe --status`, `--system-proxy on|off`, `--mode`,
`--profile`, `--select <group> <node>`, `--quit`.

Tests: `dotnet run --project windows/KiteCore.Tests`.

## Repository

```
brand/              the mark: render.swift draws every icon size, the menu bar glyph and the SVGs
core/               which mihomo is shipped (mihomo.version) and the script that fetches and verifies it
docs/               design notes, a sample profile, screenshots
packages/KiteKit/   Swift package shared by the Apple apps: profiles, subscriptions, overrides, the mihomo API client
macos/              the macOS app (SwiftUI; project.yml → xcodegen)
omarchy/            the Omarchy 4.0 (Linux) native Quickshell plugin, CLI controller, and systemd service
windows/            the Windows app (WinUI 3; KiteCore is everything without UI)
android/            the Android app (Kotlin, Jetpack Compose + Material 3, VpnService + hev-socks5-tunnel)
```

Other platforms get their own top-level directory (`ios/`, …) next to `macos/`.

## Credits

KiteLink is a shell around [mihomo](https://github.com/MetaCubeX/mihomo) (GPL-3.0, run as a separate process and
distributed unmodified), with geo data from [meta-rules-dat](https://github.com/MetaCubeX/meta-rules-dat), TUN-to-SOCKS5 bridging on Android by [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel), and YAML handling by [Yams](https://github.com/jpsim/Yams) (Swift) / [SnakeYAML](https://bitbucket.org/snakeyaml/snakeyaml) (Android) / [YamlDotNet](https://github.com/aaubry/YamlDotNet) (Windows). Its profile handling follows the conventions set by [Clash Verge Rev](https://github.com/clash-verge-rev/clash-verge-rev).

KiteLink's own code is [MIT](LICENSE).
