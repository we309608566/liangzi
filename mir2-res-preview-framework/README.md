# Mir2 Resource Preview Framework

Android project for inspecting original Mir2 WIL/WIX assets and locally previewing source-backed character, monster and fixed-position effect sequences.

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

The app reads existing client resources without modifying source files.

- Core sprite libraries: `/storage/emulated/0/mir2/Data`
- Monster libraries: only source-component names with verified `Data/` filename bindings are opened; unresolved `g_WMons[]`, Ride, NPC and KuLou component filenames remain disabled rather than probing an assumed directory.
- Weapon libraries: `Data/Weapon.wil`, `Weapon2.wil`, and `Weapon3.wil` are selected by the verified feature ranges; the `g_WWeapons[3]` filename remains unresolved and no dynamic path is guessed.
- Optional DB tables: `Data/` and versioned `Server/` trees below `/storage/emulated/0/mir2`

Grant Android's “All files access” permission when prompted. WIL/WIX pairs are scanned locally. Missing `Monster.DB` and `Magic.DB` files do not block startup. A unique server-version `Monster.DB` is selected ahead of a Data copy; multiple server-version candidates remain ambiguous and are not guessed.

## Evidence and scope

- `EXECUTION_STATUS.md`: implemented features, verified builds and remaining blockers.
- `WIL_FORMAT_VALIDATION.md`: real anniversary-client WIL/WIX sample validation.
- `ACTION_TABLE_EVIDENCE.md`: source priority, action tables, monster library mapping, weapon layers and fixed-effect evidence.

The anniversary Android port currently provides the authoritative Hum rendering/action subset. Monster Race→MA tables and Appr→WIL mapping are original-Delphi baseline fallbacks because the Android port does not implement those monster paths. The server direction 0..3 to original sprite direction 0..7 mapping remains unresolved; the preview keeps these selectors separate. Unknown original mappings remain disabled or explicitly marked unresolved. The app does not synthesize missing frame tables or asset paths.
