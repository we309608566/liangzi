# ybmir2-preview v0.1.0

First installable Android preview build for the isolated ybmir2-preview track.

## Included

- Android landscape APK with native C++17 sprite decoding and GLES2 rendering.
- Recursive WIL/WIX pair discovery under `/storage/emulated/0/mir2/`.
- Verified paired `#ILIB/#INDX` layout reader with index bounds checks.
- 8-bit palette and RGB565 sprite decode, transparent zero, and WIL hot-anchor placement.
- Library and configured action-group selection for Hum, listed monster libraries, and Prguse.
- Frame stepping, playback speeds, loop, auto-next, and a raw-index fallback for unconfigured libraries.
- GBK INI parsing foundation and five-group cache scheduling logic.

## Known limitations

- `WILI` files are detected but not decoded; their format still needs structural verification.
- Magic.ini / Monster.ini semantic group discovery is not connected yet. The current action groups
  are the explicitly configured ranges carried forward from the existing OriginalAnimConfig.
- The current canvas draws one sprite. Full multi-layer scene composition, Y-sort, and real
  five-group bitmap-cache integration remain future work.
- CI APK build and JVM tests are verified; physical-device behavior has not yet been accepted.

The release APK uses the Android debug signing identity for direct preview installation.
It is a test build, not a production-signed application.
