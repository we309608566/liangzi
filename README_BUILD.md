# ybmir2-preview 1.0 — stable baseline
Buildable Android preview shell. WIL/WIX decoding, palette loading, Magic.ini,
animation config parsing, and full Mir2 rendering are intentionally stubs.

## Locked toolchain
- AGP 8.2.2; Kotlin Gradle Plugin 1.9.0; Gradle 8.2; JDK 17
- compileSdk/targetSdk 34; minSdk 24
- NDK 26.1.10909125; CMake 3.22.1
- ABIs arm64-v8a and armeabi-v7a

Install Android SDK Platform 34, NDK 26.1.10909125, and CMake 3.22.1.
Use JDK 17. From repository root:
```sh
./gradlew --version
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```
Debug APK: app/build/outputs/apk/debug/app-debug.apk

## Storage
AssetFileManager lists visible top-level .wil files in
/storage/emulated/0/mir2/. Manifest permissions intentionally remain limited
to READ_EXTERNAL_STORAGE (maxSdk 32) and READ_MEDIA_IMAGES. Android 13/14
does not grant arbitrary .wil access through READ_MEDIA_IMAGES; empty listing
is possible. No MANAGE_EXTERNAL_STORAGE or SAF flow is included.

## Cache contract
Five-group sliding window; default hard memory ceiling 32 MiB, weighted as
width × height × 4. The cache passes the remaining byte allowance into
`SpriteSession.decodeFrame`; a real decoder must inspect frame metadata and
return `OverBudget` before allocating pixel storage when the frame cannot fit.
A rejected or incomplete preload releases all candidate frames and preserves
the previously committed window. Frames with active renderer references remain
pinned after leaving the window and count against the budget until released.
Tests use a deterministic fake decoder because the real decoder is stubbed.

## Deferred
No speculative WIL/WIX/WILI parsing, Magic.ini, palette parsing, or multi-layer
renderer implementation is included. JNI is a native-library linkage smoke test.
