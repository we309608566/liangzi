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
- `GroupWindowCache`: bounded five-group scheduling window with release callbacks.
  It does not own or clear the native WIX index table.
- Native `WilParser` for the evidenced paired `#ILIB/#INDX` layout: WIL palette,
  WIX offsets, 8-bit palette pixels, RGB565 pixels, transparent zero, bounds checks,
  frame dimensions, and hot-anchor metadata.
- Explicit `WILI` signature detection and rejection with a diagnostic. The observed
  WILI variant is not silently interpreted as #ILIB.
- GLES2 sprite renderer and `MirCanvas` entry point; the current implementation draws
  one decoded sprite at its hot anchor and bounds the temporary texture cache.
- JNI bridge, Kotlin WIL/WIX pair scanner, GBK INI reader, Android landscape shell,
  and an index-frame inspection screen.
- JVM tests for animation timing, five-group window behavior, and GBK INI parsing.
- GitHub Actions build workflow for this standalone Android module.

## Not yet implemented / must not be guessed

- The observed `WILI` Hum header and its paired index/record layout.
- Actual ten-year resource-set validation against the user's supplied Hum/Mon/Magic files.
- GBK Magic.ini / Monster.ini semantic field mapping and original action-group offset formulas.
- Action-group list UI and verified Hum/Monster/Magic action definitions. WIX is an image
  offset index, not a semantic action-group table.
- Full multi-layer scene composition, Y-sort, multi-sprite scene objects, and the
  five-group cache wired to real decoded action groups.
- A real APK build passing CI, a GitHub Release, and real-device acceptance.

## Build and acceptance status

The first CI attempts exposed an obsolete Android SDK setup-package assumption; the
workflow was corrected to install the required SDK packages explicitly. The current
workflow run must complete before any build-success claim is made.

A build or release must not be called complete until CI has built the APK. Device
behavior remains a separate real-device acceptance step.
