#!/usr/bin/env bash
set -euo pipefail

SRC="${KITELINK_HOME:-$HOME/.local/share/kitelink}"
PKG="dev.kitelink.android"
REMOTE_DIR="/sdcard/Android/data/$PKG/files"
REMOTE_ZIP="$REMOTE_DIR/sync.zip"

if [[ ! -d "$SRC" ]]; then
    echo "Error: desktop KiteLink directory not found at $SRC" >&2
    exit 1
fi

echo "==> Waiting for Android device..."
adb wait-for-device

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

chmod -R a+rX "$TMP/bundle"
(cd "$TMP/bundle" && zip -q -r "$TMP/sync.zip" .)
chmod 644 "$TMP/sync.zip"

echo "==> Pushing sync.zip ($(du -h "$TMP/sync.zip" | cut -f1)) to phone..."
adb shell "mkdir -p '$REMOTE_DIR' && rm -f '$REMOTE_ZIP'"
adb push "$TMP/sync.zip" "$REMOTE_ZIP"
adb shell "chmod 644 '$REMOTE_ZIP' 2>/dev/null || true"

echo "==> Triggering KiteLink import..."
adb shell am broadcast -a dev.kitelink.android.ACTION_IMPORT_SYNC -n "$PKG/.core.SyncReceiver"
sleep 1
adb shell "rm -f '$REMOTE_ZIP'"
adb logcat -d -s KiteStore:I | tail -n 5
echo "Synced successfully!"
