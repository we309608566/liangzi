# wiltester

Standalone Mir2 WIX/WIL/PAL asset inspection and animation test application.

## Project boundary

This repository root is the complete wiltester project. The application is independent: it does not import, execute, or consume source code or build outputs from MaterialTester, MonoGame, or another game project.

In scope:
- WIX index inspection
- WIL sprite-frame decoding
- embedded WIL RGBQUAD palette expansion
- multi-library layer selection and composition
- Delphi-original human composition (body + hair + weapon + HumEffect / Effect overlay, including WORDER and direction-dependent draw order)
- Delphi-original monster frame addressing (race action tables, appearance offsets, Mon/Dragon/Effect library groups)
- full-catalog preview sweep: every available action and all eight directions, then discovered human equipment combinations or monster appearances
- independently timed multi-track playback for character/effect/monster combinations
- playback speed, loop/once mode, and reset
- diagnostic logging

Out of scope:
- maps, networking, combat, login, NPCs, protocols, servers, and game saves

## Technology
- Go 1.22+
- Ebitengine v2.8.0

## Desktop
```sh
go mod tidy
go run .
```
The preview scans the selected resource directory for every paired `.wil` and `.wix` file. It reports incomplete or invalid pairs and continues scanning other libraries. The Android resource directory takes precedence when present.

## Android resources

On Android, tap **选择 WIL/WIX** and use the system document picker to select matching `.wil` and `.wix` files (multi-select is supported). The app copies selected files into its app-specific external files directory at `Android/data/com.wiltester/files/wiltester-resources/`; no broad “All files access” permission is requested. After copying, the app triggers a library rescan. Select matching pairs together; duplicate display names are rejected to avoid overwriting unrelated libraries. The Go scanner validates each pair and reports incomplete or invalid pairs. The sibling map and audio folders are not read. WIL frame pixel data is read on demand rather than retaining every complete library in memory. The Android activity follows device orientation.


## Original composite preview

Use the on-screen `HUM` and `MON` selectors (or `H` / `G`) to enter the Delphi-original actor preview. Human frames are resolved from the original 600-frame action blocks and composed from the matching body, hair, weapon, and effect WILs. Weapon draw order follows the original `WORDER` table; wing/effect overlays use `HumEffect.wil` or the special `Effect.wil` branch and follow the original direction-dependent layer order. Monster frames use the original race action table, appearance offset, and the matching `MonN`, `Dragon`, or `Effect` library.

Press Play (or Space) in Loop mode to sweep the available action set in order, all eight directions, and then the discovered equipment combinations / monster appearances. The sweep only advances through variants whose source WIL frames exist. Once mode plays only the currently selected action and stops at its final frame. Manual action, direction, frame, sex, dress, hair, weapon, race, and appearance controls remain available.

## Format notes
- WIL/WIX layout selection follows Delphi `VerFlag == 0`.
- Embedded palette is 256 RGBQUAD entries (B, G, R, reserved).
- WIX entries are signed 32-bit file offsets.
- Palette index zero is transparent.
- The generic preview currently uses a configurable-in-code 100 ms/frame timing placeholder for each track. This is not claimed to be the original per-animation timing. Delphi-specific effect timing rules must be added only when verified from the original client source.
- Standalone `.pal` parsing remains unimplemented because its format is not verified from authoritative Delphi source.
- Files beginning with the `WILI` signature are detected and reported as a separate unsupported variant. Their header/index layout must be verified before decoding; they are not silently treated as standard WIL.


## Android APK

The Android host is under `android/`. It embeds the Ebitengine view generated from `mobile/`.

On a machine with Go 1.22+, JDK 17, Android SDK/NDK, and Gradle 8.9 configured:

```sh
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/27.2.12479018"
scripts/build-android.sh
```

The installable, debug-certificate-signed test APK is written to
`android/app/build/outputs/apk/release/app-release.apk`.
It can be sideloaded after enabling installation from the source app. It is not
a Play Store-signed release. The `Android APK` GitHub Actions workflow builds
the same artifact and retains it as a workflow artifact for 14 days.

On Android, use the in-app **选择 WIL/WIX** button to select matching files
through the system document picker. The app imports them into its app-specific
external files cache and rescans automatically. No broad storage permission is
required. `Map` and `Wav` are not read.
