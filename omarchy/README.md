# KiteLink for Omarchy

Native Omarchy 4.0 adaptation of [KiteLink](../README.md): a first-class Quickshell bar widget & `KeyboardPanel` popup backed by a lightweight `kitelink-ctl` controller and user `systemd` service for `mihomo`.

## Architecture

- **Omarchy Native UI Plugin (`plugin/`)** — installed to `~/.config/omarchy/plugins/kitelink/`. Built entirely with Omarchy's `qs.Ui` (`Panel`, `KeyboardPanel`, `BarIconButton`, `PanelHero`, `Button`, `ButtonGroup`, `Toggle`, `ToggleSwitch`, `CursorSurface`, `TextField`, `ConfirmDialog`) and `qs.Commons` (`Color`, `Style`, `Border`). Automatically adapts to every Omarchy theme, font, corner radius, and animation setting.
- **Core & Profile Controller (`bin/kitelink-ctl`)** — installed to `~/.local/bin/kitelink-ctl`. Shares the exact `settings.json`, `profiles.json`, and Clash Verge Rev merge-override format with KiteLink macOS. Manages `mihomo` config generation, `mihomo -t` validation, selection replay, polite GNOME/Chromium system proxy (`gsettings org.gnome.system.proxy` with restore-on-off), and `proxy.env`.
- **Systemd Units (`systemd/`)** — `kitelink-core.service` runs `mihomo`, and `kitelink-update.timer` refreshes due remote subscriptions every 15 minutes.
- **URL Handler (`desktop/kitelink.desktop`)** — handles `clash://`, `clashmeta://`, and `kitelink://` one-click import links.

## Install

```sh
./omarchy/install.sh
sudo ~/.local/bin/kitelink-setup-browser-proxy   # one-time: enables live Chromium/Chrome proxy switching without restart
```

> Under Hyprland, Chromium ignores GNOME `gsettings` system proxy, so KiteLink writes a live managed policy (`/etc/chromium/policies/managed/kitelink-proxy.json`, same pattern as Omarchy's `omarchy-theme-set-browser-policy`). If you skip the `sudo` line during install, KiteLink will prompt once via Omarchy Polkit the first time you flip System Proxy on.

## Shortcuts & IPC

- **Bar icon**: Left-click toggles the panel, right-click toggles System Proxy, middle-click tests latency of the current group.
- **Inside the panel**: `j`/`k`/`h`/`l` or arrows + `Enter` pick nodes, `1`/`2`/`3` switch Rule / Global / Direct, `t` tests latency, `p` opens Profiles, `c` opens Console, `Esc` goes back or closes.
- **Shell IPC**:
  - `omarchy-shell kitelink toggle`
  - `omarchy-shell kitelink toggleProxy`
  - `omarchy-shell kitelink setMode rule|global|direct`
  - `omarchy-shell kitelink status`
- **Terminal proxy**: Decoupled from System Proxy via `terminalProxyMode` (`off` default · `follow` · `on`) in Settings, shared with KiteLink macOS. `install.sh` wires `~/.local/share/kitelink/shell-hook.sh` into `~/.bashrc` / `~/.zshrc` for zero-fork prompt sync and provides:
  - Per-shell override: `kp on` / `kp off` / `kp auto` / `kp status` (or `kitelink-proxy`)
  - Per-command escape hatches: `noproxy <cmd>` (direct) and `withproxy <cmd>` (proxied)
  - CLI controls: `kitelink-ctl terminal-proxy off|follow|on|status`, `kitelink-ctl run --direct|--proxy -- <cmd>`, `kitelink-ctl shell-init bash|zsh|fish`
  - Optional `terminalExportAllProxy` (defaults off to avoid breaking `npm`/`pip`/`curl`; uses `socks5h://` when enabled) and `terminalBypass` (extra `NO_PROXY` hosts for terminals only).
