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

CI releases use a stable, public **preview-only debug signing key** and monotonically increasing version codes. If upgrading from an APK built before this stable key was introduced, uninstall the old APK once; later preview APKs can update in place. This key is not suitable for production or Play Store distribution.

## Runtime assets

The app reads existing client resources without modifying source files.

- Core sprite libraries: `/storage/emulated/0/mir2/Data`
- Monster libraries: original `GetMonImg` paths are followed (`Data/Mon{unit+1}.wil`, `Data/Dragon.wil`, `Data/Effect.wil`, and `Graphics/Monster/{unit}.wil` for units ≥1000); a real matching WIL/WIX pair is required before rendering.
- Weapon libraries: original `GetWWeaponImg` selects `Data/Weapon.wil` for FileIdx<100 and `Graphics/Weapon/{FileIdx}.wil` for FileIdx≥100. `Weapon2.wil` and `Weapon3.wil` are independently browsable only; they are not substituted into that original action path.
- Optional DB tables: `Data/` and versioned `Server/` trees below `/storage/emulated/0/mir2`

Grant Android's “All files access” permission when prompted. WIL/WIX pairs are scanned locally. The preview exposes a 0.25×–4.00× speed control; it scales playback intervals without modifying the source action constants. Missing `Monster.DB` and `Magic.DB` files do not block startup. A unique server-version `Monster.DB` is selected ahead of a Data copy; multiple server-version candidates remain ambiguous and are not guessed.

## Evidence and scope

- `EXECUTION_STATUS.md`: implemented features, verified builds and remaining blockers.
- `WIL_FORMAT_VALIDATION.md`: real anniversary-client WIL/WIX sample validation.
- `ACTION_TABLE_EVIDENCE.md`: source priority, action tables, monster library mapping, weapon layers and fixed-effect evidence.

The highest-priority ten-anniversary Android migration source is `we309608566/mir2` branch `android-client-rebuild` at pinned commit `1e306daad5c380ed41c20e3cb40b6f80bf9091c` (the relevant Android source and WIL/WIX blobs are identical at later sample-export commit `01043bc8557d29cdc2fb4d520bdaf6c7e752e160`); the original Delphi client `lzxsz/MIR2` is second priority. `we309608566/mir2-debug@a74dd05f` is the separate Android168 C++/JNI/Kotlin architecture baseline. Monster Race→MA tables and Appr→WIL mapping are grounded in the second-priority original Delphi client because the Android port does not implement those monster paths. For ordinary monsters, the original client passes the received message `dir` unchanged into `m_btDir` and uses it directly in the action-frame stride; there is no client-side 0..7 remapping. The migration source does not implement the ordinary monster direction message path. The second-priority original Delphi client passes the received ordinary-actor message `dir` unchanged into `m_btDir` and uses it directly as the sprite direction slot. The local simulated server deliberately retains the user-locked 0..3 input range and passes those four values through unchanged; compass order is not inferred, and the original server's actual message range remains unverified. Race 50 follows the separate NPC path and is excluded from ordinary monster playback. Unknown original mappings remain disabled or explicitly marked unresolved. The app does not synthesize missing frame tables or asset paths.

## Latest installable preview APK

- [Download app-debug.apk](https://github.com/we309608566/liangzi/releases/download/preview-da64cd3b64aa9c62f3f13deeeed6b7decd1a52e6/app-debug.apk)
- [SHA-256 checksum file](https://github.com/we309608566/liangzi/releases/download/preview-da64cd3b64aa9c62f3f13deeeed6b7decd1a52e6/SHA256SUMS.txt)
- [Build and verification workflow](https://github.com/we309608566/liangzi/actions/runs/53189569409)
