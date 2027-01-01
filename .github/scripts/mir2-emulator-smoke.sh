#!/usr/bin/env bash
set -euo pipefail

APK="mir2-res-preview-framework/app/build/outputs/apk/debug/app-debug.apk"
unzip -l "$APK" | grep -F "lib/x86_64/libmir2preview.so"
adb install -r "$APK"
adb shell mkdir -p /sdcard/mir2/Data
adb shell appops set com.ybmir2.preview MANAGE_EXTERNAL_STORAGE allow
adb shell am start -W -n com.ybmir2.preview/com.mir2.preview.MainActivity
sleep 8
PID="$(adb shell pidof com.ybmir2.preview | tr -d '\r')"
test -n "$PID"
ACTIVITIES="$(adb shell dumpsys activity activities)"
printf '%s\n' "$ACTIVITIES" | grep -F "com.mir2.preview.MainActivity"
mkdir -p mir2-emulator-smoke
adb exec-out screencap -p > mir2-emulator-smoke/empty-data-startup.png
adb logcat -d -t 3000 > mir2-emulator-smoke/logcat.txt
if grep -E "FATAL EXCEPTION|Fatal signal" mir2-emulator-smoke/logcat.txt; then
  echo "Fatal Android process error detected in emulator logcat" >&2
  exit 1
fi
