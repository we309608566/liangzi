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

The Kotlin layer includes source-backed Hum resource lookup, the exact Delphi WORDER table,
HumActorSceneBuilder, and HumActorSceneRenderer. The builder requires an explicit
libraryKey-to-ID map and reports missing libraries instead of guessing filenames or
silently redirecting resources. The renderer adapter must be called on the GLSurfaceView
renderer thread.

The native scene path draws all parts from one shared actor origin and applies each decoded
sprite's Delphi px/py offsets. This differs from the centered single-sprite debug preview.
Parser open/close can run away from the GL thread; preload, texture release, surface
operations, and scene rendering must run on the renderer's current GL thread.

## Delphi shared library filenames verified against the pinned source

The resource names are confirmed by
`lzxsz/MIR2@98711dad31567d9a7e272956f6c5a2487000848`:

- `GameOfMir/MirClient/Share.pas`: `Data/Hum.wil`, `Data/Hair.wil`,
  `Data/Weapon.wil`, `Data/Magic.wil`, and `Data/Magic2.wil`.
- `GameOfMir/MirClient/MShare.pas`: `InitWMImagesLib` initializes the
  `g_WMagicImages` and `g_WMagic2Images` objects from the two Magic constants.
- `Actor.pas` uses the Magic library for Hum hit and weapon-break overlays;
  `magiceff.pas` selects the appropriate library for other effect classes.

## Shared Hum and effect library registry

`HumLibraryRegistry` resolves shared libraries only from the canonical `Data`
directory. Native IDs 1..5 are stable process-lifetime bindings:
`WHumImg`=1, `WHairImg`=2, `WWeapon`=3, `WMagicImages`=4,
and `WMagic2Images`=5. External equipment libraries use disjoint ID ranges
(10,000+FileIdx for Human and 20,000+FileIdx for Weapon).

Only `Data/Hum.wil` is mandatory. Hair, Weapon, Magic, and Magic2 are optional
independent libraries. Missing or invalid optional pairs disable only their own
component/effect; they do not disable base Hum rendering. Ambiguous optional
candidates are not selected. The registry reads actual image counts for each
successfully opened library.

## Hum effect frame addressing

`HumEffectFrameResolver` records the two HumActor effects whose addressing
and timing are explicit in the pinned Delphi source:

- Weapon-break effect: `Magic.wil`, base 3750, eight directions with a
  ten-index stride, five frames, independently advanced every 120 ms.
- Hit effect: `GetEffectBase(number - 1, 1)`, then direction stride 10 and
  the actor action's frame offset. The active five-entry hit base table is
  `800, 1410, 1700, 3480, 3390`; hit numbers 6 and 7 select `Magic2.wil`
  with base zero in the Delphi selector branch.

Source: `GameOfMir/MirClient/Actor.pas` (fixed commit
`98711dad31567d9a7e272956f6c5a2487000848`), constants near line 31,
`THumActor.Run` near lines 3554-3585, and `THumActor.DrawChr` near
lines 3938-3960; `GameOfMir/MirClient/magiceff.pas`, `GetEffectBase`
near lines 334-401. These are frame-addressing rules only; effect activation,
actor-state wiring, texture pinning, and compositing remain separate integration work.
