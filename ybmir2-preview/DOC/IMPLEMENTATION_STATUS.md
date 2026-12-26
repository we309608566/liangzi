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

## Implemented in this commit

- `AnimPlayer`: monotonic-clock frame stepping, supported speeds 0.25/0.5/1/2/4,
  loop, single-step, pause/play, and one-shot auto-next notification.
- `GroupWindowCache`: bounded five-group decoded-bitmap window with release callbacks.
  It does not own or clear the native WIX index table.

## Not yet implemented / must not be guessed

- Exact WIL/WIX variants and record layouts for each real supplied resource set.
  In particular, the observed `WILI` Hum header must not be treated as the unrelated
  `#ILIB` layout without format evidence.
- GBK Magic.ini / Monster.ini field mapping and original action-group offset formulas.
- Hum direction/action ranges and their source-verified frame index tables.
- Native decode, palette conversion, JNI marshaling, OpenGL scene canvas, anchor
  placement, multi-layer composition, and Android UI integration.

A build or release must not be called complete until the above implementation is
finished and CI has built the APK. Device behavior remains a separate real-device
acceptance step.
