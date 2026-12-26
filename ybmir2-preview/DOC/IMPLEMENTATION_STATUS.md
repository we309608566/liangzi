# ybmir2-preview implementation status

This directory is an isolated implementation track. It does not replace or rewrite the
existing `android-engine/` project.

## Fixed requirements

- Android Kotlin + NDK C++17; no login, network, or pathfinding.
- Resource root: `/storage/emulated/0/mir2/`.
- WIL/WIX index stays resident while the library is open.
- Decoded sprite bitmaps use a center-plus-two-neighbors window (maximum five groups).
- Playback is only a time-driven way to inspect action frames. The rendering owner is
  the Mir2 scene canvas, not a video surface or video-player pipeline.
- User-supplied frame indices, frame counts, frame times, loop flags, and original
  configuration semantics must be preserved exactly.

## Implemented in the current branch

- `AnimPlayer`: monotonic-clock frame stepping, speeds 0.25/0.5/1/2/4, loop,
  single-step, pause/play, and one-shot auto-next notification.
- `GroupWindowCache`: bounded five-group scheduling window connected to GLES texture
  preloading/release through JNI. It rebuilds the window after GL context recreation
  and does not own or clear the native WIX index table.
- Native `WilParser` for the Delphi legacy/current WIL/WIX header layouts, including
  Pascal short-string titles, version-dependent palette/index offsets and 8/12-byte image records. The separate
  anniversary #ILIB path retains its +40 version flag, 56/48-byte headers, 8/12-byte
  records and 8-bit/RGB565 pixel modes. Both paths include bounds checks and Delphi-correct
  positive frame offsets.
- Explicit `WILI` signature detection and rejection with a diagnostic. The observed
  WILI variant is not silently interpreted as #ILIB.
- GLES2 sprite renderer and `MirCanvas` entry point; the current implementation draws
  one decoded sprite using Delphi positive `px/py` offsets. Five-group frames use reference-counted pins until explicit release; raw-index textures
  are evictable, and partial group preloads roll back.
- JNI bridge, Kotlin WIL/WIX pair scanner, GBK INI reader, Android landscape shell,
  two-level library/action-group selection for the explicitly configured libraries,
  frame stepping, speed selection, loop and auto-next controls. Unknown libraries
  remain in raw-index inspection mode instead of receiving guessed action groups.
- JVM tests for animation timing, five-group window behavior, GL-context cache rebuild,
  GBK INI parsing, and semantic directional / Magic sequence generation. Native host fixtures cover Delphi legacy/current layouts, anniversary indexed-8/RGB565,
  and WILI rejection.
- GitHub Actions build workflow for this standalone Android module.

## Not yet implemented / must not be guessed

- The observed `WILI` Hum header and its paired index/record layout.
- Actual ten-year resource-set validation against the user's supplied Hum/Mon/Magic files.
- Verified-config adapters that map the actual GBK Magic.ini / Monster.ini fields into typed action definitions.
- Automatic INI-driven Magic.ini / Monster.ini action-group discovery. The built-in Delphi Hum action table has now been transcribed as typed definitions (14 action entries, preserving start/frame/skip/ftime and numeric usetick) and expanded to eight directions by the sequence builder. Delphi's table does not declare loop flags, so the table uses a documented non-looping preview default rather than claiming a source value. A new `ActionSequenceBuilder`
  now converts typed definitions into semantic sequences: directional actions use
  `start + direction * (frameCount + skipCount)`, Hum retains `usesTick`, and Magic
  effects use a continuous frame range with layer / attachment metadata. This builder
  is covered by JVM tests but is not yet connected to the UI or a real INI schema. The currently exposed
  Hum, m001-m007, m010, m012, and Prguse group ranges are copied unchanged from the
  existing approved OriginalAnimConfig; they are not claimed as a general INI parser.
- Full multi-layer scene composition, Y-sort, and multi-sprite scene objects.
- The v0.1.1 candidate includes the separate Delphi and anniversary parser paths,
  reference-counted five-group texture caching, and the corrected positive px/py draw
  offsets. GitHub Release v0.1.1 is published with Debug and Release APK assets.
  Real-device acceptance is still outstanding.

## Build and acceptance status

GitHub Actions run #29 and run #31 passed the JVM unit tests and produced Debug and Release
APKs for arm64-v8a and armeabi-v7a. GitHub Release v0.1.0 exists and is signed with the
generated Android debug key for preview installation. It is not production-signed.

CI run 52014221841 passed native parser fixtures, JVM unit tests, Debug and Release APK
builds, artifact upload, and GitHub Release publication. Release page:
https://github.com/we309608566/liangzi/releases/tag/ybmir2-preview-v0.1.1
The physical-device acceptance step remains outstanding; CI success does not claim that
the APK has been installed or tested on the user phone.
