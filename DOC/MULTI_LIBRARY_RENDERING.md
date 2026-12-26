# Multi-library WIL rendering

The active Android source tree is under `app/src/main`; this document describes the
native multi-library API implemented there.

- Library ID 0 is reserved for the legacy/default parser.
- Positive IDs each own an independent `WilParser` instance.
- GPU texture identity is `(uint64_t(libraryId) << 32) | frameIndex`.
- `SpriteDrawCommand` carries both `libraryId` and `frameIndex`; scene drawing resolves
  the same composite key used by preload and release.
- Closing or replacing a positive library ID releases its cached GPU textures.
- Group preload pins frames transactionally: if one frame fails, only frames pinned by
  that preload attempt are unpinned.

JNI methods are declared in `NativeSpriteBridge.kt`:
`nativeOpenLibrary`, `nativeLibraryImageCount`, `nativeCloseLibrary`,
`nativePreloadLibraryFrames`, `nativeReleaseLibraryFrames`, and
`nativeRenderLibraryScene`.

This is the native multi-library foundation only. Kotlin Hum equipment-to-library ID
resolution, Delphi WORDER data, full effect passes, and real-device composition testing
remain outstanding. Methods that touch GL textures must be invoked on the renderer's
current GL thread.
