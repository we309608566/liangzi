# ybmir2-preview

Android local Mir2 asset preview application.

## Build pins
- Gradle 8.4
- Android Gradle Plugin 8.3.0
- Kotlin 1.9.20
- JDK 17
- Android SDK 34 / minSdk 24 / targetSdk 34
- NDK 27.0.12077973
- CMake 3.22.1
- ABIs: arm64-v8a, armeabi-v7a

## Data
Place WIL/WIX files under `/storage/emulated/0/mir2/Data` and CSV files under
`/storage/emulated/0/mir2/Data/preview_config/`.

The app currently scans WIL/WIX pairs and loads configured animation names. Native
code only identifies the WILI signature and isolates it from legacy WIL handling.
Actual WIX index parsing, palette decoding, RGBA frame decoding, frame timing,
hotspot placement, multi-layer rendering, additive blending, shared 32 MiB cache,
and Swappy integration are not implemented yet. The preview canvas deliberately
shows a truthful placeholder rather than fabricated decoded frames.

The sample CSV indices in the delivery brief are unverified examples, not validated
10th-anniversary asset mappings.

## CI
GitHub Actions runs unit tests and builds Debug and Release APKs for both ABIs.
Download APKs from the workflow run's Artifacts section. A tagged GitHub Release
will be added after the build has been verified.
