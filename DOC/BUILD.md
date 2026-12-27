# Build and test

## GitHub Actions

The standalone module is built by `.github/workflows/ybmir2-preview.yml`.

- Trigger: push to `ybmir2-preview-foundation` when `app/**`, `DOC/**`, root Gradle configuration, or this workflow changes; manual workflow dispatch is also enabled.
- GitHub Actions: checkout v7, setup-java v6, setup-gradle v6, setup-android v4, upload-artifact v7 (Node 24-compatible action releases).
- JDK: 17.
- Gradle: 8.9.
- Android SDK: API 34.
- NDK: 27.2.12479018.
- CMake: 3.22.1.
- Tasks: native C++ WIL/WIX fixture tests, JVM unit tests, Debug APK, Release APK.
- Artifacts: `ybmir2-preview-apks`.

The v0.1.1 build uses versionCode 2 / versionName 0.1.1. Published release:
https://github.com/we309608566/liangzi/releases/tag/ybmir2-preview-v0.1.1
The Release build uses the generated Android debug signing key so the test APK can be
installed directly. It is not a production signing identity, and the key may differ between
CI runs. If Android rejects an update because the signatures differ, uninstall the previous
preview APK before installing the new one.

## Device acceptance

1. Copy the paired resource files into `/storage/emulated/0/mir2/` (the app scans recursively).
2. Install the APK and grant the requested all-files access on Android 11 or newer.
3. Select a WIL library, then one of the explicitly configured action groups.
4. Check frame stepping, 0.25x–4x speed, loop, auto-next, transparency, and hot-anchor placement.
5. For an unsupported library, use raw index inspection; do not infer action groups from WIX offsets.
6. A `WILI` library currently reports an unsupported-format diagnostic. It is not a supported test asset yet.

A successful CI build is not the same as real-device acceptance. Record Android version,
device model, library name, and the first failing frame index when reporting a device issue.
