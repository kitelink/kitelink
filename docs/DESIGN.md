# Design notes

What KiteLink is for, and the decisions that follow from it. Every platform's app should be recognisable from this
page.

## The story

> I got a subscription link from my provider. I want my Mac to use it, and now and then I want to change the node.

That is the whole job for most people, and it is two actions: **import** and **pick**. KiteLink is designed so that
those two are the product and everything else is a drawer you can open.

1. **Import** — first launch is one field. Paste the link, press Return. The profile is named by the provider
   (`content-disposition`), its quota and expiry come from `subscription-userinfo`, its refresh interval from
   `profile-update-interval`. There is nothing to configure before the node list appears.
2. **Pick** — the window is the list: groups on the left with what each is using, the selected group's nodes on the
   right as a grid of small cards (two columns at the smallest window, 700 × 518, more as it widens). One click
   selects. Latency is already there, because a group is tested the first time it is shown.
3. **Leave** — close the window. The kite stays in the menu bar with the switch, the mode and the same node lists.

## Rules

- **The window is the node list.** No dashboard, no home page of cards. Traffic is two numbers in the footer.
- **Set-once things live in Settings**, never in the main window: ports, bypass list, launch at login, User-Agent.
- **Rare things live behind one more click**: profiles (a sheet), overrides (a sheet from there), logs and
  connections (a separate Console window).
- **Nothing is hidden for good.** Whatever a profile can express in mihomo, an override can change, and the generated
  config is a readable file.
- **Leave the Mac as we found it.** System Proxy saves the previous settings of every network service and restores
  them when it is switched off, on quit, and when the core dies; without a saved state it only switches off services
  that still point at KiteLink's own port, so settings that are not ours are never touched. One reconcile loop moves
  the Mac to what the switch asks for, however fast the switch is flipped. A core left over from a killed run is
  cleaned up on the next start.
- **Say what is wrong in the user's terms.** "Port 7890 is in use by another app. Quit it, or change the port in
  Settings › Proxy.", not a bind error. Background refresh failures stay on the profile row; they do not interrupt.
- **Names are data, not decoration.** The flag column is derived from the node name (flag emoji, ISO code or place
  name); when the system cannot draw a flag, the region code stands in.

## Compatibility

- **Core**: stock mihomo, run as a child process and driven through its external controller
  (`127.0.0.1:<controller port>`, a random secret per launch). The pinned version is in `core/mihomo.version`.
- **Profiles**: Clash / mihomo YAML, as served to Clash Verge Rev. Subscriptions are fetched with a User-Agent that
  starts with `ClashMeta/` — providers decide what to send from the start of that string.
- **Overrides**: the Clash Verge Rev *Merge* keys (`prepend-rules`, `append-rules`, `prepend-proxies`,
  `append-proxies`, `prepend-proxy-groups`, `append-proxy-groups`; any other top-level key replaces the profile's).
  Order: profile → global override → profile override → the keys KiteLink owns.
- **Keys KiteLink owns** (always written last): `mixed-port`, `allow-lan`, `external-controller`, `secret`, `mode`,
  `log-level`, `ipv6`, `unified-delay`, `tcp-concurrent`, `profile.store-selected`; other listeners and
  `external-ui` are removed; `tun.enable` is forced off until the helper exists.
- **Links**: `clash://install-config?url=…`, `clashmeta://…` and `kitelink://install?url=…` open the import sheet
  with the link filled in.

## Files

```
~/Library/Application Support/KiteLink/
  settings.json            app and core settings
  profiles.json            the profile list (name, link, usage, selections per group)
  profiles/<id>.yaml       each profile as the provider sent it
  overrides/global.yaml    overrides/<id>.yaml
  core/config.yaml         generated; what mihomo runs
  core/                    cache.db, geo data, mihomo.pid
  logs/core.log
  system-proxy-before.json present only while System Proxy is on
```

The same files are in `%LOCALAPPDATA%\KiteLink` on Windows, so a folder can be carried from one to the other.

`KITELINK_HOME=/some/dir` points the app at another folder (development, tests).
`KITELINK_PROXY_SERVICES="Thunderbolt Bridge"` limits System Proxy to the named network services, for testing it on
a machine that is in use.

## Structure

`packages/KiteKit` holds everything that is not UI — `Profile`, `Subscription` (fetch + headers), `ConfigBuilder`
(overrides and owned keys, on Yams nodes so key order survives), `ClashAPI` (REST and websocket streams), `NodeName`
(flag and region from a name), `VergeImport`, `Store`. It builds for macOS and iOS and has the unit tests.

`macos/KiteLink` is the SwiftUI shell: `AppModel` (the one observable object), `CoreProcess`, `SystemProxy`, the
views, and the menu bar extra. Debug builds include a small local HTTP driver (`KITELINK_DEBUG_PORT`) that dispatches
real mouse and key events, used to test the app end to end from a script.

`windows/KiteCore` is the same set of parts in C# (YAML on YamlDotNet nodes), without UI, plus `AppModel`, `CoreProcess` and
`SystemProxy`. The core runs in a job object that Windows closes with the app, so a killed KiteLink leaves no core behind.
System Proxy uses the WinINet per-connection options; those have no CIDR entries, so ranges in the bypass list are written
out as wildcards. `windows/KiteLink` is the WinUI 3 shell. A named pipe, one per data folder, keeps the app single and
carries the command line.

## Personal connectivity utilities ("Water & Electricity")

KiteLink's long-term scope is the small set of foundational personal-web utilities that behave like water and
electricity — always on, quietly routed, and shared across every device a person owns:

1. **Proxy (`Nodes`)** — public internet egress through Clash / mihomo subscriptions. Remains the default view and
   the core identity (*"the window is the node list"*).
2. **Mesh (`Tailnet`)** — private device-to-device connectivity over Tailscale / Headscale (`*.ts.net`,
   `100.64.0.0/10`, MagicDNS, subnet routes, exit nodes). Implemented using mihomo's embedded `tsnet` outbound
   (`type: tailscale` + `tailscale://Tailscale` DNS policy), so public proxy routing and private mesh networking run
   **simultaneously inside a single tunnel / Android `VpnService`** with zero dual-VPN conflict.
3. **AI Plans (`Profiles › AI Plans`)** — personal LLM coding-plan API aggregation (built around a local or
   Tailnet-hosted [Magpie](https://github.com/yetone/magpie) gateway pooling Claude, OpenAI, Copilot, GLM, Kimi, etc.
   behind one OpenAI/Anthropic-compatible endpoint). Over KiteLink's embedded Tailnet, any phone or tablet can reach
   a desktop Magpie instance (`http://<host>.<tailnet>.ts.net:3425`) and inspect pooled models without extra setup.

### Navigation architecture & minimalism guardrails

Primary navigation contains **only peer-level utility domains** (`Proxy` · `Tailnet` · `AI Plans`) — never a mix of
one utility's sub-pages alongside another top-level utility:

- **`Proxy`** — default screen is the node list; Proxy-specific secondary tools live in its top bar (`Profiles`
  via the active profile chip, `Console` for logs & connections, `Proxy Settings` for ports, overrides, geo data, and
  split-tunnel bypass apps).
- **`Tailnet`** — self-contained mesh workspace: Tailnet hero + scoped `Routing & Identity` settings alongside the
  searchable `Devices` grid, plus a `Console` shortcut pre-filtered to `[Tailscale]` logs.
- **`AI Plans`** — self-contained Magpie hub: Gateway hero + scoped `Gateway Settings` (endpoint, API key, copyable
  OpenAI `/v1` & Anthropic base URLs, Tailnet transport link) alongside the searchable `Models` grid.
- **Zero clutter when unused.** If Tailscale is off, `Proxy` shows nothing extra. If Magpie is unconfigured,
  `AI Plans` stays a single calm setup workspace rather than a noisy telemetry dashboard.
- **Shared plain-JSON schema.** Optional utilities live in `settings.json` alongside `core` so macOS, Omarchy,
  Android, and future clients stay interoperable:

  ```json
  {
    "core": { "mixedPort": 7890, "controllerPort": 9090, "mode": "rule" },
    "tailscale": {
      "enabled": false,
      "hostname": "",
      "authKey": "",
      "controlURL": "",
      "acceptRoutes": true,
      "exitNode": "",
      "exitNodeAllowLAN": true,
      "dialerProxy": ""
    },
    "magpie": {
      "enabled": false,
      "endpoint": "",
      "apiKey": ""
    }
  }
  ```

## Next

- Privileged helper → TUN mode on macOS, and the system proxy for non-admin users
- Signed, notarised builds and in-app updates
- Bring the shared `tailscale` and `magpie` utility panels to macOS and Omarchy
- Share-link subscriptions (base64 lists) converted to a profile
- Windows: code signing (Smart App Control may refuse unsigned apps), TUN mode, a tested arm64 build
- iOS (Network Extension) on the same KiteKit
