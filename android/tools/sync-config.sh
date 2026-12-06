#!/usr/bin/env bash
set -euo pipefail

SRC="${KITELINK_HOME:-$HOME/.local/share/kitelink}"
PKG="dev.kitelink.android"
REMOTE_DIR="/sdcard/Android/data/$PKG/files"
REMOTE_ZIP="$REMOTE_DIR/sync.zip"

ADB=(adb)
if [[ -n "${ADB_SERIAL:-}" ]]; then
    ADB=(adb -s "$ADB_SERIAL")
fi

if [[ ! -d "$SRC" ]]; then
    echo "Error: desktop KiteLink directory not found at $SRC" >&2
    exit 1
fi

echo "==> Waiting for Android device..."
"${ADB[@]}" wait-for-device

echo "==> Packing sync.zip from $SRC..."
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/bundle/profiles" "$TMP/bundle/overrides" "$TMP/bundle/core"

[[ -f "$SRC/settings.json" ]] && cp "$SRC/settings.json" "$TMP/bundle/settings.json"
[[ -f "$SRC/profiles.json" ]] && cp "$SRC/profiles.json" "$TMP/bundle/profiles.json"

for f in "$SRC"/profiles/*.yaml; do
    [[ -f "$f" ]] || continue
    base="$(basename "$f")"
    [[ "$base" == ._* ]] && continue
    cp "$f" "$TMP/bundle/profiles/$base"
done

for f in "$SRC"/overrides/*.yaml; do
    [[ -f "$f" ]] || continue
    base="$(basename "$f")"
    [[ "$base" == ._* ]] && continue
    cp "$f" "$TMP/bundle/overrides/$base"
done

for geo in country.mmdb geoip.metadb geosite.dat; do
    [[ -f "$SRC/core/$geo" ]] && cp "$SRC/core/$geo" "$TMP/bundle/core/$geo"
done

# Optionally export Tailscale peer directory from desktop tailscaled
if command -v tailscale >/dev/null 2>&1 && command -v python3 >/dev/null 2>&1; then
    if tailscale status --json >"$TMP/ts_raw.json" 2>/dev/null; then
        python3 - "$TMP/ts_raw.json" "$TMP/bundle/tailscale-peers.json" <<'PY' || true
import json, sys

with open(sys.argv[1], "r", encoding="utf-8") as f:
    raw = json.load(f)

suffix = (raw.get("MagicDNSSuffix") or "").strip().rstrip(".")
peers = []
seen = set()

def add_node(node):
    if not isinstance(node, dict):
        return
    ips = node.get("TailscaleIPs") or []
    ipv4 = next((ip for ip in ips if "." in ip), ips[0] if ips else "")
    host = (node.get("HostName") or "").strip()
    dns = (node.get("DNSName") or "").strip().rstrip(".")
    key = (ipv4 or host).lower()
    if not key or key in seen:
        return
    seen.add(key)
    peers.append({
        "hostName": host or ipv4,
        "dnsName": dns,
        "os": (node.get("OS") or "").strip(),
        "ip": ipv4,
        "online": bool(node.get("Online", False)),
        "exitNodeOption": bool(node.get("ExitNodeOption", False)),
        "lastSeen": (node.get("LastSeen") or "").strip(),
    })

add_node(raw.get("Self"))
for node in (raw.get("Peer") or {}).values():
    add_node(node)

if peers or suffix:
    with open(sys.argv[2], "w", encoding="utf-8") as out:
        json.dump({"magicDnsSuffix": suffix, "peers": peers}, out, indent=2)
    print(f"    Included {len(peers)} Tailnet peers ({suffix or 'no MagicDNS suffix'})")
PY
    fi
fi

chmod -R a+rX "$TMP/bundle"
(cd "$TMP/bundle" && zip -q -r "$TMP/sync.zip" .)
chmod 644 "$TMP/sync.zip"

echo "==> Pushing sync.zip ($(du -h "$TMP/sync.zip" | cut -f1)) to device..."
"${ADB[@]}" shell "mkdir -p '$REMOTE_DIR' && rm -f '$REMOTE_ZIP'"
"${ADB[@]}" push "$TMP/sync.zip" "$REMOTE_ZIP"
"${ADB[@]}" shell "chmod 644 '$REMOTE_ZIP' 2>/dev/null || true"

echo "==> Triggering KiteLink import..."
"${ADB[@]}" shell am broadcast -a dev.kitelink.android.ACTION_IMPORT_SYNC -n "$PKG/.core.SyncReceiver"
for _ in 1 2 3 4 5 6 7 8 9 10; do
    if ! "${ADB[@]}" shell "test -f '$REMOTE_ZIP'" 2>/dev/null; then
        break
    fi
    sleep 0.5
done
"${ADB[@]}" shell "rm -f '$REMOTE_ZIP'"
"${ADB[@]}" logcat -d -s KiteStore:I | tail -n 5
echo "Synced successfully!"
