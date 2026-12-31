# ybmir2-preview

Android local Mir2 preview-engine prototype. This branch currently validates the **in-process server/client packet boundary** and Monster.DB catalog loading; it is not yet a real WIL/WIX animation player.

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
- Client-side `MirActionResolver` currently contains **unverified placeholder numbers**. It is not an authoritative 10th-anniversary action table.
- Eight-way joystick input is wired to direction packets. Monster direction values outside 0..3 are clamped to 0; the mapping/order of those four values remains unverified.
- CI runs JVM unit tests and builds/verifies Debug and Release APK artifacts.

## Explicitly incomplete — do not treat as delivered

- `WilWixLoader.decodeFrame` is deliberately disabled. Real WIL/WIX index parsing, pixel decoding, palette handling and frame rendering are not implemented in this branch.
- The scene currently draws diagnostic circles and frame numbers, not original sprites.
- Direction packets currently change facing only; there is no verified world movement, coordinate unit, movement speed, collision or pathing model.
- Action start-frame ranges, direction layout, timing, layer composition and hotX/hotY rules are not verified against the target client. Placeholder frame sequences must not be represented as original behavior.
- The scene does not yet implement verified multi-layer rendering, original Y-sort semantics, or a decoded-frame cache with a 32 MiB byte-accurate budget.
- Device-side permission, real Monster.DB loading and real WIL/WIX playback have not been verified merely by CI.

## Evidence policy

Keep three categories separate:
1. **Verified** — directly supported by target-version files or repeatable tests.
2. **Porting implementation** — Android-side behavior whose assumptions are explicit.
3. **Blocked / unverified** — retain a stub, diagnostic status and test; do not guess defaults or claim original compatibility.

## CI artifacts

GitHub Actions run unit tests, build the installable Debug APK, verify the Debug APK, build the Release APK and verify its artifact. These are workflow artifacts, not a formal GitHub Release or a claim that real sprite playback works.
