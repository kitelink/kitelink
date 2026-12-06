#!/usr/bin/env bash
# Fetches and SHA-256 verifies the pinned Android native binaries:
#   - mihomo (android-arm64-v8) from core/mihomo.version -> app/src/main/jniLibs/arm64-v8a/libmihomo.so
#   - hev-socks5-tunnel (v2.20.0 AAR)                    -> app/libs/hev-socks5-tunnel.aar
set -euo pipefail

ANDROID_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
REPO_ROOT="$(cd "$ANDROID_ROOT/.." && pwd)"
VERSION_FILE="$REPO_ROOT/core/mihomo.version"

MIHOMO_OUT="$ANDROID_ROOT/app/src/main/jniLibs/arm64-v8a/libmihomo.so"
TPROXY_VER="2.20.0"
TPROXY_SHA="ae8a2e96b80b4eccccd037805a4bb4a278090c89dbcae8bc6fcb7634e9a255b9"
TPROXY_OUT="$ANDROID_ROOT/app/libs/hev-socks5-tunnel.aar"

mkdir -p "$(dirname "$MIHOMO_OUT")" "$(dirname "$TPROXY_OUT")"

sha256_of() {
    if command -v sha256sum >/dev/null 2>&1; then
        sha256sum "$1" | awk '{print $1}'
    else
        shasum -a 256 "$1" | awk '{print $1}'
    fi
}

line="$(grep -v '^#' "$VERSION_FILE" | grep 'mihomo-android-arm64-v8-' | head -1)"
[[ -n "$line" ]] || { echo "No pinned mihomo-android-arm64-v8 entry in $VERSION_FILE" >&2; exit 1; }
MIHOMO_TAG="$(echo "$line" | awk '{print $1}')"
MIHOMO_ASSET="$(echo "$line" | awk '{print $2}')"
MIHOMO_SHA="$(echo "$line" | awk '{print $3}')"

have_mihomo=""
[[ -f "$MIHOMO_OUT" ]] && have_mihomo="$(sha256_of "$MIHOMO_OUT")"
if [[ "$have_mihomo" != "$MIHOMO_SHA" ]]; then
    echo "==> Fetching mihomo $MIHOMO_TAG ($MIHOMO_ASSET)..."
    curl -fsSL --retry 3 -o "$MIHOMO_OUT.gz" \
        "https://github.com/MetaCubeX/mihomo/releases/download/$MIHOMO_TAG/$MIHOMO_ASSET"
    gunzip -f "$MIHOMO_OUT.gz"
    chmod 755 "$MIHOMO_OUT"
    got="$(sha256_of "$MIHOMO_OUT")"
    [[ "$got" == "$MIHOMO_SHA" ]] || { echo "SHA-256 mismatch for libmihomo.so: $got" >&2; rm -f "$MIHOMO_OUT"; exit 1; }
fi

have_tproxy=""
[[ -f "$TPROXY_OUT" ]] && have_tproxy="$(sha256_of "$TPROXY_OUT")"
if [[ "$have_tproxy" != "$TPROXY_SHA" ]]; then
    echo "==> Fetching hev-socks5-tunnel $TPROXY_VER..."
    curl -fsSL --retry 3 -o "$TPROXY_OUT" \
        "https://github.com/heiher/hev-socks5-tunnel/releases/download/$TPROXY_VER/hev-socks5-tunnel.aar"
    got="$(sha256_of "$TPROXY_OUT")"
    [[ "$got" == "$TPROXY_SHA" ]] || { echo "SHA-256 mismatch for hev-socks5-tunnel.aar: $got" >&2; rm -f "$TPROXY_OUT"; exit 1; }
fi

echo "==> Android native dependencies verified."
