# Mir2 Resource Preview Framework

Android project for inspecting the original Mir2 WIL/WIX assets and locally previewing verified character, monster and fixed-effect animation sequences.

## Build

Requirements:
- JDK 17
- Android SDK platform 34 and build-tools 34.0.0
- NDK 26.1.10909125
- CMake 3.22.1

The committed Gradle wrapper pins Gradle 8.2.1:

```sh
cd mir2-res-preview-framework
./gradlew --no-daemon testDebugUnitTest
./gradlew --no-daemon assembleDebug
```

APK output:

`app/build/outputs/apk/debug/app-debug.apk`

## Runtime assets

The app reads the existing client data directory without modifying source files:

`/storage/emulated/0/mir2/Data`

Grant Android's “All files access” permission when prompted. WIL/WIX pairs are scanned locally. `Monster.DB` and `Magic.DB` are optional and are not startup requirements.

## Evidence and scope

- `EXECUTION_STATUS.md`: implemented features, verified builds and remaining blockers.
- `WIL_FORMAT_VALIDATION.md`: real anniversary-client WIL/WIX sample validation.
- `ACTION_TABLE_EVIDENCE.md`: action, monster library, weapon layer and fixed-effect source evidence.

Unknown original mappings remain disabled or explicitly marked unresolved; the app does not synthesize missing frame tables or asset paths.
