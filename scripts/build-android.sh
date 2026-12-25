#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

: "${ANDROID_HOME:?`ANDROID_HOME must point to the Android SDK`}"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"

mkdir -p android/app/libs android/app/build/outputs/apk/release
go install github.com/hajimehoshi/ebiten/v2/cmd/ebitenmobile@v2.8.0
ebitenmobile bind -target android -javapkg com.wiltester -o android/app/libs/wiltester.aar ./mobile

cd android
gradle --no-daemon --stacktrace :app:assembleRelease
printf '\nAPK: %s\n' "$ROOT/android/app/build/outputs/apk/release/app-release-unsigned.apk"
