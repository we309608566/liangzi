# ybmir2-preview

Android local Mir2 preview-engine prototype. The current branch implements the in-process server/client business-packet boundary, Monster.DB catalog loading, and a bounded indexed-frame extraction path. It is **not yet an original-sprite animation player**.

## Locked build baseline

- Gradle 8.2 / Android Gradle Plugin 8.2.2
- Kotlin 1.9.0 / JDK 17
- compileSdk 34 / minSdk 24 / targetSdk 34
- NDK 26.1.10909125
- Application ID / namespace: `com.ybmir2.preview`
- Portrait activity; Android 11+ requests MANAGE_EXTERNAL_STORAGE at runtime.

## Runtime data locations

- Client resources: `/storage/emulated/0/mir2/Data`
- Monster database lookup: `/storage/emulated/0/mir2/Data/Monster.DB`, then `/storage/emulated/0/mir2/mirserver/Mud2/DB/Monster.DB`
- The database is read-only. No action CSV, MDB or JSON lookup table is required by the current packet path.

## Implemented and test-covered

- Paradox 7 Monster.DB reader with synthetic-format unit tests and a conservative DBF fallback.
- `LocalNetBus` keeps client-to-server and server-to-client callbacks separate.
- `GameServer` sends typed business packets (entity ID, player/monster flag, Appr, direction and action); packets do not carry frame indices or frame arrays.
- `MirActionResolver` deliberately returns no action spec/frame sequence until original action constants are verified; no synthetic frame ranges are generated.
- Eight-way joystick input is wired to direction packets. Monster direction values outside 0..3 are clamped to 0; the mapping/order of those four values remains unverified.
- `WilWixLoader` contains a random-access indexed-frame extraction implementation and synthetic unit tests for signed hot offsets, frame boundaries and index bounds. It returns indexed pixels plus raw RGBQUAD palette bytes; it does not yet produce a rendered bitmap.
- The client repository's real `Data/Hum.WIX` was inspected: 57,648 bytes, WEMADE INDX signature, 14,400 frames, offset table at byte 48, first offsets 1080 / 5348 / 9616 / 13884 / 18152, final frame offset 52,464,844.
- The paired `Data/Hum.wil` is a Git LFS object (52,464,856 bytes; SHA-256 `d66f7b4cf1d69d713a8e12f66b5c90e7fa7634be0f6fedb1145a9deae3f24604`). The current GitHub file reader exposes only its 133-byte LFS pointer, not the object bytes. Therefore the WIL header, palette and frame records have **not** yet been byte-verified against that real sample. The parser's WIL layout assumptions remain provisional.
- CI runs JVM unit tests and builds/verifies Debug and Release APK artifacts.

## Explicitly incomplete — do not treat as delivered

- The indexed-frame decoder is not yet connected to `SceneCanvas`; the scene still draws diagnostic circles and labels, not original sprites.
- Real WIL frame-record offsets, record header variant, palette interpretation/alpha and frame pixels still need validation against the actual LFS object. Synthetic tests validate implementation behavior only, not compatibility with the target client files.
- Direction packets currently change facing only; there is no verified world movement, coordinate unit, movement speed, collision or pathing model.
- Action start-frame ranges, direction layout, timing, layer composition and hotX/hotY rendering rules are not verified against the target client.
- The scene does not yet implement verified multi-layer rendering, original Y-sort semantics, or a decoded-frame cache with a 32 MiB byte-accurate budget.
- Device-side permission, real Monster.DB loading and real WIL/WIX playback have not been verified merely by CI.

## Evidence policy

Keep three categories separate:
1. **Verified** — directly supported by target-version files or repeatable tests.
2. **Porting implementation** — Android-side behavior whose assumptions are explicit.
3. **Blocked / unverified** — retain a stub, diagnostic status and test; do not guess defaults or claim original compatibility.

## CI artifacts

GitHub Actions run unit tests, build the installable Debug APK, verify the Debug APK, build the Release APK and verify its artifact. These are workflow artifacts, not a formal GitHub Release or a claim that real sprite playback works.
