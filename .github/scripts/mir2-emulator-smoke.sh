#!/usr/bin/env bash
set -euo pipefail

APK="mir2-res-preview-framework/app/build/outputs/apk/debug/app-debug.apk"
unzip -l "$APK" | grep -F "lib/x86_64/libmir2preview.so"

# The emulator runner already unlocks the device. Avoid sending HOME during early
# boot: on this API 30 image it can race vold/FUSE startup and disconnect /sdcard.
adb wait-for-device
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

mkdir -p mir2-emulator-smoke
# Install diagnostics before touching emulated shared storage.
capture_diagnostics() {
  adb exec-out screencap -p > mir2-emulator-smoke/exit-screen.png 2>/dev/null || true
  adb shell dumpsys activity activities > mir2-emulator-smoke/activities.txt 2>&1 || true
  adb shell dumpsys window > mir2-emulator-smoke/windows.txt 2>&1 || true
  adb logcat -d -t 12000 > mir2-emulator-smoke/logcat.txt 2>&1 || true
  adb shell 'mount; echo ===VOLUMES===; sm list-volumes all; echo ===STORAGE===; ls -la /storage/emulated /storage/emulated/0 /sdcard' > mir2-emulator-smoke/storage-diagnostics.txt 2>&1 || true
}
trap capture_diagnostics EXIT

# Android 11's emulated-storage FUSE can remain disconnected even after
# sys.boot_completed=1. Wait for the media FUSE provider to settle before
# writing to shared storage; poking vold during provider startup can reset it.
STORAGE_READY=0
for attempt in $(seq 1 40); do
  if adb shell 'test -d /storage/emulated/0 && touch /storage/emulated/0/.mir2_storage_probe && rm /storage/emulated/0/.mir2_storage_probe'; then
    STORAGE_READY=1
    break
  fi
  if [ "$attempt" -eq 10 ] || [ "$attempt" -eq 20 ] || [ "$attempt" -eq 30 ]; then
    adb shell 'sm list-volumes all; mount | grep -E "emulated|sdcard|fuse"; getprop | grep -E "vold|storage|fuse"' >> mir2-emulator-smoke/storage-diagnostics.txt 2>&1 || true
  fi
  sleep 3
done
if [ "$STORAGE_READY" -eq 1 ]; then
  # A first successful touch is not sufficient: the media provider may still
  # be restarting and vold can tear down the FUSE mount seconds later.
  sleep 20
  if ! adb shell 'test -d /storage/emulated/0 && touch /storage/emulated/0/.mir2_storage_probe && rm /storage/emulated/0/.mir2_storage_probe'; then
    STORAGE_READY=0
  fi
fi
if [ "$STORAGE_READY" -ne 1 ]; then
  echo "Emulated shared storage did not become writable and stable" >&2
  adb shell 'sm list-volumes all; mount; getprop | grep -E "vold|storage|fuse"' >&2 || true
  exit 1
fi
adb shell 'mkdir -p /storage/emulated/0/mir2/Data && test -d /storage/emulated/0/mir2/Data'
adb push /tmp/Test.wil /storage/emulated/0/mir2/Data/Test.wil
adb push /tmp/Test.wix /storage/emulated/0/mir2/Data/Test.wix
adb push /tmp/Monster.DB /storage/emulated/0/mir2/Data/Monster.DB
adb push /tmp/Magic.DB /storage/emulated/0/mir2/Data/Magic.DB
adb shell 'test -s /storage/emulated/0/mir2/Data/Test.wil && test -s /storage/emulated/0/mir2/Data/Test.wix'
adb shell appops set com.ybmir2.preview MANAGE_EXTERNAL_STORAGE allow

# Do not use am start -W: on this cold Android 11 emulator it can time out
# even after ActivityTaskManager has resumed MainActivity successfully.
adb shell am start -n com.ybmir2.preview/com.mir2.preview.MainActivity
RESUMED=""
for attempt in $(seq 1 30); do
  RESUMED="$(adb shell dumpsys activity activities | grep -m1 'mResumedActivity' || true)"
  if printf '%s' "$RESUMED" | grep -Fq "com.mir2.preview.MainActivity"; then
    break
  fi
  sleep 2
done
printf '%s\n' "$RESUMED" | grep -F "com.mir2.preview.MainActivity"

# Android 11's cold first-boot SystemUI can time out while its own services
# initialize, independently of the preview process. Dismiss only that overlay;
# then verify MainActivity still owns focus and no ANR dialog covers the UI.
sleep 5
WINDOW_STATE="$(adb shell dumpsys window)"
if printf '%s' "$WINDOW_STATE" | grep -Fq "Application Not Responding: com.android.systemui"; then
  # The dialog dims the entire app and makes a correctly rendered sprite look
  # black in screenshots. Select Wait, then verify the ANR window is gone.
  adb shell input tap 540 1090
  sleep 8
  WINDOW_STATE="$(adb shell dumpsys window)"
  if printf '%s' "$WINDOW_STATE" | grep -Fq "Application Not Responding: com.android.systemui"; then
    adb shell input keyevent 4
    sleep 3
    adb shell input tap 540 1090
    sleep 5
    WINDOW_STATE="$(adb shell dumpsys window)"
  fi
fi
if printf '%s' "$WINDOW_STATE" | grep -Fq "Application Not Responding:"; then
  echo "System ANR dialog still covers the preview UI" >&2
  exit 1
fi
printf '%s' "$WINDOW_STATE" | grep -Fq "Application Not Responding:" && {
  echo "System ANR dialog still covers the preview UI after Wait" >&2
  exit 1
}
printf '%s' "$WINDOW_STATE" | grep -Fq "com.ybmir2.preview/com.mir2.preview.MainActivity" || {
  echo "Preview Activity window is absent after SystemUI recovery" >&2
  exit 1
}

# Capture the real app frame and renderer diagnostics. UIAutomator's API 30
# XML serializer crashes on the legacy Monster.DB fixture's embedded U+0000
# entity-name byte, so it is deliberately excluded from this renderer smoke test.
adb exec-out screencap -p > mir2-emulator-smoke/real-hum-frame.png
adb shell dumpsys window > mir2-emulator-smoke/windows.txt
adb logcat -d -t 12000 > mir2-emulator-smoke/logcat.txt

test -s mir2-emulator-smoke/real-hum-frame.png

# Verify that the captured preview canvas contains the decoded real sprite,
# rather than accepting EGL/log markers when SurfaceView composition is blank.
python3 - <<'PY'
from PIL import Image
image = Image.open("mir2-emulator-smoke/real-hum-frame.png").convert("RGB")
width, height = image.size
# The sprite is centered in the upper preview canvas. Exclude the lower UI,
# where system dialogs or controls may legitimately be present.
region = image.crop((int(width * 0.35), int(height * 0.12),
                     int(width * 0.65), int(height * 0.27)))
background = (17, 16, 14)
visible = sum(
    1 for red, green, blue in region.getdata()
    if max(abs(red - background[0]), abs(green - background[1]),
           abs(blue - background[2])) > 18
)
print(f"Preview canvas non-background pixels: {visible}")
if visible < 300:
    raise SystemExit("Real sprite is not visibly composited in the preview canvas")
PY
grep -Fq "DIAG EGL_READY" mir2-emulator-smoke/logcat.txt
grep -Fq "SINGLE_DECODE" mir2-emulator-smoke/logcat.txt
grep -Fq "SINGLE_HANDOFF" mir2-emulator-smoke/logcat.txt
grep -Fq "DIAG BODY_TEXTURE" mir2-emulator-smoke/logcat.txt
grep -Fq "DIAG DRAW_GEOMETRY" mir2-emulator-smoke/logcat.txt
grep -Fq "DIAG DRAW_RESULT" mir2-emulator-smoke/logcat.txt
if grep -Eq "ANR in com.ybmir2.preview|Fatal signal .*com.ybmir2.preview" mir2-emulator-smoke/logcat.txt; then
  echo "Preview app ANR or fatal native signal detected" >&2
  exit 1
fi
