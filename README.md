# ybmir2-preview

Android local Mir2 WIL/WIX resource preview and evidence-gated action-engine foundation.

## Locked build baseline

- Gradle 8.2
- Android Gradle Plugin 8.2.2
- Kotlin 1.9.0
- JDK 17
- compileSdk 34 / minSdk 24 / targetSdk 34
- NDK 26.1.10909125
- CMake 3.22.1
- ABIs: arm64-v8a, armeabi-v7a
- Package: `com.ybmir2.preview`

## Resource locations

- Client WIL/WIX/PAL: `/storage/emulated/0/mir2/Data`
- Server-side entity database: `/storage/emulated/0/mir2/server/<version>/DBC/Monster.DB`
- `Magic.DB` is optional and is not a client animation map.
- No MDB, CSV, converted resource index, or invented mapping is required.

## Implemented foundations

- Legacy WIL/WIX frame count and frame decoding are handled by the existing native decoder; WILI is isolated and rejected by the legacy path.
- Raw WIL frame browsing is a diagnostic path and is intentionally separate from semantic action playback.
- The shared decoded-sprite group cache has a 32 MiB budget and a current-group ±2 window.
- `MirActionResolver` requires an explicit verified evidence record and blocks missing or invalid action definitions.
- The native DBC loader is reused by the Kotlin preview-engine catalog loader; it does not add fabricated monster rows.
- The in-process preview scheduler, typed local message bus, and actor-state adapter are added as engine foundations.

## Explicitly incomplete

- No source-verified production action table is currently available. Idle/walk/attack playback must remain blocked until the original action ranges, direction layout, frame timing, layer and hotspot rules are evidenced.
- Multi-actor scene composition, original Y-sort, per-layer rendering, and joystick-to-verified-action integration are not yet delivered.
- DBC field compatibility must be checked against the exact server-version database supplied by the user.
- Raw sequential WIL browsing is not original character or monster animation.

## CI

GitHub Actions workflow `.github/workflows/android.yml` runs unit tests, builds the Debug APK, verifies its signature/package/ABIs and checks that MDB/CSV files are absent. CI artifacts are test builds, not formal GitHub Releases.
