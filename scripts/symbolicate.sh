#!/usr/bin/env bash
# Symbolicate the last native crash on the connected device with
# ndk-stack, using the unstripped libraries from this build.
# Usage: scripts/symbolicate.sh [abi] [cmake-build-type]
set -euo pipefail

ABI="${1:-arm64-v8a}"
BUILD_TYPE="${2:-Debug}"
NDK_VERSION="28.2.13676358"

SDK_DIR="${ANDROID_HOME:-}"
if [[ -z "$SDK_DIR" ]]; then
    SDK_DIR="$(sed -n 's/^sdk\.dir=//p' local.properties)"
fi
NDK_STACK="$SDK_DIR/ndk/$NDK_VERSION/ndk-stack"

CXX_DIR="app/build/intermediates/cxx/$BUILD_TYPE"
SYM_DIR="$(ls -d "$CXX_DIR"/*/obj/"$ABI")"
echo "Symbols: $SYM_DIR"

adb logcat -b crash -d \
    | "$NDK_STACK" -sym "$SYM_DIR"
