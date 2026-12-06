#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ANDROID_SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/.local/opt/android-sdk}}"
ANDROID_NDK="${ANDROID_NDK_HOME:-$(ls -d "$ANDROID_SDK"/ndk/* 2>/dev/null | sort -V | tail -1 || true)}"
GRADLE_BIN="${GRADLE_BIN:-$(command -v gradle || echo "$HOME/.local/opt/gradle-8.11.1/bin/gradle")}"

if [[ ! -d "$ANDROID_SDK" ]]; then
    echo "Android SDK not found. Set ANDROID_HOME." >&2
    exit 1
fi
if [[ -z "$ANDROID_NDK" || ! -d "$ANDROID_NDK" ]]; then
    echo "Android NDK not found under $ANDROID_SDK/ndk. Set ANDROID_NDK_HOME." >&2
    exit 1
fi

HOST_TAG="linux-x86_64"
[[ "$(uname -s)" == "Darwin" ]] && HOST_TAG="darwin-x86_64"
CLANG="$ANDROID_NDK/toolchains/llvm/prebuilt/$HOST_TAG/bin/aarch64-linux-android29-clang"

export ANDROID_HOME="$ANDROID_SDK"

if [[ ! -f "$ROOT/local.properties" ]]; then
    echo "sdk.dir=$ANDROID_SDK" > "$ROOT/local.properties"
fi

if [[ ! -f "$ROOT/app/src/main/jniLibs/arm64-v8a/libmihomo.so" || ! -f "$ROOT/app/libs/hev-socks5-tunnel.aar" ]]; then
    "$ROOT/tools/fetch-deps.sh"
fi

echo "==> Compiling 16KB page-aligned libkitelink_exec.so..."
mkdir -p "$ROOT/app/src/main/jniLibs/arm64-v8a"
"$CLANG" -shared -fPIC -O2 -Wall -Wextra -Wl,-z,max-page-size=16384 \
    -o "$ROOT/app/src/main/jniLibs/arm64-v8a/libkitelink_exec.so" \
    "$ROOT/jni/kitelink_exec.c"

PROXY_ARGS=()
PROXY_URL="${https_proxy:-${HTTPS_PROXY:-${http_proxy:-${HTTP_PROXY:-}}}}"
if [[ -n "$PROXY_URL" ]]; then
    HOST_PORT="${PROXY_URL#*://}"
    HOST_PORT="${HOST_PORT%%/*}"
    P_HOST="${HOST_PORT%:*}"
    P_PORT="${HOST_PORT##*:}"
    if [[ -n "$P_HOST" && -n "$P_PORT" && "$P_HOST" != "$P_PORT" ]]; then
        PROXY_ARGS+=("-Dhttp.proxyHost=$P_HOST" "-Dhttp.proxyPort=$P_PORT" "-Dhttps.proxyHost=$P_HOST" "-Dhttps.proxyPort=$P_PORT")
    fi
fi

echo "==> Building KiteLink Android APK with Gradle..."
(cd "$ROOT" && "$GRADLE_BIN" "${PROXY_ARGS[@]}" --console=plain :app:assembleDebug --no-daemon "$@")

mkdir -p "$ROOT/.build"
cp "$ROOT/app/build/outputs/apk/debug/app-debug.apk" "$ROOT/.build/kitelink-android.apk"
ls -lh "$ROOT/.build/kitelink-android.apk"
echo "Done: $ROOT/.build/kitelink-android.apk"
