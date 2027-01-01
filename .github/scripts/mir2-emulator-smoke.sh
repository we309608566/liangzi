#!/usr/bin/env bash
set -euo pipefail

APK="mir2-res-preview-framework/app/build/outputs/apk/debug/app-debug.apk"
RESOURCE_DIR="mir2-res-preview-framework/app/src/test/resources"
unzip -l "$APK" | grep -F "lib/x86_64/libmir2preview.so"

# Let the first-boot Android launcher finish before installing the preview app.
adb shell input keyevent 3 || true
sleep 15
adb install -r "$APK"

# Use the complete 14,400-frame Hum library from the highest-priority
# anniversary Android client repository, fetched through Git LFS by the workflow.
cp anniversary-client/Data/Hum.wil /tmp/Hum.wil
cp anniversary-client/Data/Hum.WIX /tmp/Hum.WIX
python3 - <<'PY'
from pathlib import Path
wil = Path("/tmp/Hum.wil").read_bytes()
wix = Path("/tmp/Hum.WIX").read_bytes()
assert wil[:5] == b"#ILIB" and len(wil) == 52464856
assert wix[:5] == b"#INDX" and len(wix) == 57648
PY
# Push the real server-side Paradox DB fixtures as optional runtime inputs.
# The client must still start if either file is absent; this smoke includes both
# to exercise native detection, Kotlin table decoding and the entity selector.
python3 - <<'PY'
import base64
import pathlib
resources = pathlib.Path("mir2-res-preview-framework/app/src/test/resources")
pathlib.Path("/tmp/Monster.DB").write_bytes(base64.b64decode((resources / "mir2-repository-Monster.DB.b64").read_text()))
pathlib.Path("/tmp/Magic.DB").write_bytes(base64.b64decode((resources / "mir2-repository-Magic.DB.b64").read_text()))
PY
adb shell mkdir -p /sdcard/mir2/Data
adb push /tmp/Hum.wil /sdcard/mir2/Data/Hum.wil
adb push /tmp/Hum.WIX /sdcard/mir2/Data/Hum.WIX
adb push /tmp/Monster.DB /sdcard/mir2/Data/Monster.DB
adb push /tmp/Magic.DB /sdcard/mir2/Data/Magic.DB
adb shell appops set com.ybmir2.preview MANAGE_EXTERNAL_STORAGE allow
adb shell am start -W -n com.ybmir2.preview/com.mir2.preview.MainActivity
sleep 12

FOCUS="$(adb shell dumpsys window | grep -m1 'mCurrentFocus' || true)"
# The Android 11 first-boot FallbackHome process can occasionally show a
# system-only ANR dialog. Wait for it only when that system window owns focus.
if printf '%s' "$FOCUS" | grep -q 'com.android.settings'; then
  adb shell input tap 350 1058
  sleep 5
fi

PID="$(adb shell pidof com.ybmir2.preview | tr -d '\r')"
test -n "$PID"
ACTIVITIES="$(adb shell dumpsys activity activities)"
printf '%s\n' "$ACTIVITIES" | grep -F "com.mir2.preview.MainActivity"
FOCUS="$(adb shell dumpsys window | grep -m1 'mCurrentFocus' || true)"
printf '%s\n' "$FOCUS" | grep -F "com.ybmir2.preview"

mkdir -p mir2-emulator-smoke
adb exec-out screencap -p > mir2-emulator-smoke/real-hum-frame.png
adb shell uiautomator dump /sdcard/window.xml >/dev/null
adb pull /sdcard/window.xml mir2-emulator-smoke/window.xml
adb logcat -d -t 6000 > mir2-emulator-smoke/logcat.txt

python3 - <<'PY'
import re
import xml.etree.ElementTree as ET
root = ET.parse("mir2-emulator-smoke/window.xml").getroot()
texts = [node.attrib.get("text", "") for node in root.iter()]
assert any("Hum 待机" in value for value in texts), texts
assert any("60×71" in value for value in texts), texts
# A decoded Monster.DB must expose entity navigation controls. Magic.DB is
# reported as data only and must not be used as a client animation mapping.
assert any("下一实体" in value for value in texts), texts
assert any("SELECT_ENTITY" in value for value in texts), texts
play = next(node for node in root.iter() if node.attrib.get("text") == "播放")
bounds = re.search(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", play.attrib["bounds"])
assert bounds, play.attrib
x1, y1, x2, y2 = map(int, bounds.groups())
print((x1 + x2) // 2, (y1 + y2) // 2)
PY
read -r PLAY_X PLAY_Y < <(python3 - <<'PY'
import re
import xml.etree.ElementTree as ET
root = ET.parse("mir2-emulator-smoke/window.xml").getroot()
play = next(node for node in root.iter() if node.attrib.get("text") == "播放")
x1, y1, x2, y2 = map(int, re.search(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", play.attrib["bounds"]).groups())
print((x1 + x2) // 2, (y1 + y2) // 2)
PY
)
adb shell input tap "$PLAY_X" "$PLAY_Y"
sleep 600ms
adb shell uiautomator dump /sdcard/window-after.xml >/dev/null
adb pull /sdcard/window-after.xml mir2-emulator-smoke/window-after.xml
python3 - <<'PY'
import re
import xml.etree.ElementTree as ET
def hum_frame(path):
    root = ET.parse(path).getroot()
    for node in root.iter():
        value = node.attrib.get("text", "")
        if value.startswith("Hum 待机"):
            match = re.search(r"#(\d+)", value)
            if match:
                return int(match.group(1))
    raise AssertionError("Hum frame status missing in " + path)
before = hum_frame("mir2-emulator-smoke/window.xml")
after = hum_frame("mir2-emulator-smoke/window-after.xml")
assert after != before, {"before": before, "after": after}
PY
if grep -Eq "ANR in com.ybmir2.preview|FATAL EXCEPTION|Fatal signal" mir2-emulator-smoke/logcat.txt; then
  echo "App ANR or fatal Android process error detected" >&2
  exit 1
fi
