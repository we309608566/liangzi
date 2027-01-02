#!/usr/bin/env bash
set -euo pipefail

APK="mir2-res-preview-framework/app/build/outputs/apk/debug/app-debug.apk"
unzip -l "$APK" | grep -F "lib/x86_64/libmir2preview.so"

# Let the first-boot Android launcher finish before installing the preview app.
adb shell input keyevent 3 || true
adb install -r "$APK"

# Push a compact real Hum frame extracted from the highest-priority anniversary
# client sample. This exercises the production WIL reader without shipping the
# entire 52 MiB LFS library in this repository's smoke-test environment.
python3 - <<'PY'
import base64
import pathlib
import zlib
resources = pathlib.Path("mir2-res-preview-framework/app/src/test/resources")
pathlib.Path("/tmp/Test.wil").write_bytes(zlib.decompress(base64.b64decode(
    (resources / "hum-anniversary-real-frame.wil.zlib.b64").read_text().strip()
)))
pathlib.Path("/tmp/Test.wix").write_bytes(base64.b64decode(
    (resources / "hum-anniversary-real-frame.wix.b64").read_text().strip()
))
PY

# Push exact read-only Paradox DB fixtures from the mir2/mirserver deployment.
python3 - <<'PY'
import base64
import pathlib
resources = pathlib.Path("mir2-res-preview-framework/app/src/test/resources")
pathlib.Path("/tmp/Monster.DB").write_bytes(base64.b64decode((resources / "mir2-repository-Monster.DB.b64").read_text()))
pathlib.Path("/tmp/Magic.DB").write_bytes(base64.b64decode((resources / "mir2-repository-Magic.DB.b64").read_text()))
PY

# Keep adbd unrooted while accessing emulated shared storage.
# On API 30, switching adbd to root can tear down the FUSE-backed /sdcard
# mount and make /sdcard return "Transport endpoint is not connected".
adb wait-for-device
adb shell 'mkdir -p /sdcard/mir2/Data && test -d /sdcard/mir2/Data'
adb push /tmp/Test.wil /sdcard/mir2/Data/Test.wil
adb push /tmp/Test.wix /sdcard/mir2/Data/Test.wix
adb push /tmp/Monster.DB /sdcard/mir2/Data/Monster.DB
adb push /tmp/Magic.DB /sdcard/mir2/Data/Magic.DB
adb shell 'test -s /sdcard/mir2/Data/Test.wil && test -s /sdcard/mir2/Data/Test.wix'
adb shell appops set com.ybmir2.preview MANAGE_EXTERNAL_STORAGE allow
adb shell am start -W -n com.ybmir2.preview/com.mir2.preview.MainActivity

FOCUS="$(adb shell dumpsys window | grep -m1 'mCurrentFocus' || true)"
# The Android 11 first-boot FallbackHome process can occasionally show a
# system-only ANR dialog. Wait for it only when that system window owns focus.
if printf '%s' "$FOCUS" | grep -q 'com.android.settings'; then
  adb shell input tap 350 1058
fi

PID="$(adb shell pidof com.ybmir2.preview | tr -d '\r')"
test -n "$PID"
ACTIVITIES="$(adb shell dumpsys activity activities)"
printf '%s\n' "$ACTIVITIES" | grep -F "com.mir2.preview.MainActivity"
FOCUS="$(adb shell dumpsys window | grep -m1 'mCurrentFocus' || true)"
printf '%s\n' "$FOCUS" | grep -F "com.ybmir2.preview"

mkdir -p mir2-emulator-smoke
adb exec-out screencap -p > mir2-emulator-smoke/real-hum-frame.png
timeout 15s adb shell uiautomator dump /sdcard/window.xml >/dev/null
 timeout 10s adb pull /sdcard/window.xml mir2-emulator-smoke/window.xml
adb logcat -d -t 6000 > mir2-emulator-smoke/logcat.txt

python3 - <<'PY'
import xml.etree.ElementTree as ET
root = ET.parse("mir2-emulator-smoke/window.xml").getroot()
texts = [node.attrib.get("text", "") for node in root.iter()]
assert any("60×71" in value for value in texts), texts
# A decoded Monster.DB must expose entity navigation controls and semantic
# SELECT_ENTITY state. Magic.DB is metadata only, never a client action map.
assert any("下一实体" in value for value in texts), texts
assert any("SELECT_ENTITY" in value for value in texts), texts
PY
if grep -Eq "ANR in com.ybmir2.preview|FATAL EXCEPTION|Fatal signal" mir2-emulator-smoke/logcat.txt; then
  echo "App ANR or fatal Android process error detected" >&2
  exit 1
fi
