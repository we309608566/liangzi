# Multi-library native sprite rendering

Each opened WIL/WIX pair receives a positive integer library ID. Library ID 0 remains the
legacy/default parser used by the original preview API.

The GL texture identity is the 64-bit composite key
`(uint64_t(libraryId) << 32) | frameIndex`. Equal frame indices in different WIL files
therefore cannot alias the same texture. Parser instances are held independently in the
native registry, and scene draw commands carry both library ID and frame index.

New JNI entry points are exposed by `NativeSpriteBridge`:
- `nativeOpenLibrary` / `nativeLibraryImageCount` / `nativeCloseLibrary`
- `nativePreloadLibraryFrames` / `nativeReleaseLibraryFrames`
- `nativeRenderLibraryScene`

This is the native foundation for composing Hum body, hair, and weapon sources. It does
not yet choose Hum equipment IDs or WORDER values, nor does it claim a verified character
render; those remain driven by the Delphi-derived lookup and layer configuration.
