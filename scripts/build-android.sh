#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

: "${ANDROID_HOME:?ANDROID_HOME must point to the Android SDK}"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"

prepare() {
  mkdir -p android/app/libs android/app/build/outputs/apk/release
  go install github.com/hajimehoshi/ebiten/v2/cmd/ebitenmobile@v2.8.0
  # Ebitengine 2.8.0's gomobile binding tool invokes gobind from a temporary
  # module. Keep its bind generator package in this module graph so gobind can
  # resolve it when loading the generated Android binding package.
  go get github.com/ebitengine/gomobile/bind@v0.0.0-20240911145611-4856209ac325
  # Ensure the Ebitengine module checksum is present before loading its
  # Android-only mobile-view package.
  go mod download github.com/hajimehoshi/ebiten/v2@v2.8.0
  echo "=== Android mobile-view package selection (arm64) ==="
  GOOS=android GOARCH=arm64 CGO_ENABLED=1 go list -json -tags android github.com/hajimehoshi/ebiten/v2/mobile/ebitenmobileview
}

bind() {
  ebitenmobile bind -target android -tags android -javapkg com.wiltester -o android/app/libs/wiltester.aar ./mobile
  test -s android/app/libs/wiltester.aar
  ls -lh android/app/libs/wiltester.aar
}

build_apk() {
  test -s android/app/libs/wiltester.aar
  cd android
  gradle --no-daemon --stacktrace :app:assembleRelease
  test -s app/build/outputs/apk/release/app-release.apk
  printf '\\nAPK: %s\\n' "$ROOT/android/app/build/outputs/apk/release/app-release.apk"
}

case "${1:-all}" in
  prepare) prepare ;;
  bind) bind ;;
  apk) build_apk ;;
  all) prepare; bind; build_apk ;;
  *) echo "Usage: $0 [prepare|bind|apk|all]" >&2; exit 2 ;;
esac
