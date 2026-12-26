# Multi-library WIL rendering

The active Android source tree is under `app/src/main`; this document describes the
native multi-library API implemented there.

- Library ID 0 is reserved for the legacy/default parser.
- Positive IDs each own an independent `WilParser` instance.
- GPU texture identity is `(uint64_t(libraryId) << 32) | frameIndex`.
- `SpriteDrawCommand` carries both `libraryId` and `frameIndex`; scene drawing resolves
  the same composite key used by preload and release.
- Parser open/close is independent from GPU texture deletion. Reusing an ID is rejected while it is open; call nativeReleaseLibraryTextures on the GL renderer thread, then nativeCloseLibrary, before reopening that ID.
- Group preload pins frames transactionally: if one frame fails, only frames pinned by
  that preload attempt are unpinned.

JNI methods are declared in `NativeSpriteBridge.kt`:
`nativeOpenLibrary`, `nativeLibraryImageCount`, `nativeCloseLibrary`,
`nativePreloadLibraryFrames`, `nativeReleaseLibraryFrames`,
`nativeReleaseLibraryTextures`, and `nativeRenderLibraryScene`.

The Kotlin layer now includes source-backed Hum resource lookup, the exact Delphi WORDER table, HumActorSceneBuilder, and HumActorSceneRenderer. The builder requires an explicit libraryKey-to-ID map and reports missing libraries instead of guessing filenames or silently redirecting resources. The renderer adapter must be called on the GLSurfaceView renderer thread.

The native scene path draws all parts from one shared actor origin and applies each decoded sprite's Delphi px/py offsets. This differs from the centered single-sprite debug preview. Parser open/close can run away from the GL thread; preload, texture release, surface operations, and scene rendering must run on the renderer's current GL thread. Full UI selection of dress/sex/weapon/hair features, automatic discovery of Delphi global-library file names, remaining effect passes, and real-device composition testing are still outstanding.
