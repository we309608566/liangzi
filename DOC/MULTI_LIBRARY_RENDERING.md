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

## Delphi Hum resource filenames verified against the pinned source

The resource names are now confirmed from the pinned Delphi source
`lzxsz/MIR2@98711dad31567d9a7e272956f6c5a2487000848`:

- `GameOfMir/MirClient/Share.pas`: `HUMIMGIMAGESFILE = 'Data\\Hum.wil'`,
  `HAIRIMGIMAGESFILE = 'Data\\Hair.wil'`, and
  `WEAPONIMAGESFILE = 'Data\\Weapon.wil'`.
- `GameOfMir/MirClient/MShare.pas` initializes the three corresponding
  global libraries from those constants (`InitWMImagesLib`, lines 656-672).
- `Actor.pas` reads the body, hair, and weapon from those independent libraries;
  external dress/weapon variants use the separate `Graphics/Human/{FileIdx}.wil`
  and `Graphics/Weapon/{FileIdx}.wil` rules documented by `HumResourceLookup`.

### First live scene-renderer connection

The Hum preview now opens the selected Hum WIL a second time as native library ID 1
and routes the semantic action's current frame through `HumActorSceneBuilder`
and `HumActorSceneRenderer`. The initial actor is deliberately the source-backed
base combination (dress 0, sex 0, no weapon, no hair) so no unverified appearance
IDs are invented. The native multi-library renderer receives the body library
key `WHumImg` mapped to ID 1. Hair, weapon, alternate dress/weapon libraries,
and their user-selectable appearance controls remain follow-up work.


### Shared Hum library registry

`HumLibraryRegistry` now resolves the Delphi shared libraries only from the
canonical `Data` directory (directory and file matching are case-insensitive
for Android copies): `Hum.wil`, `Hair.wil`, and `Weapon.wil`. The registry
assigns stable process-lifetime native IDs 1, 2, and 3 to `WHumImg`,
`WHairImg`, and `WWeapon`, respectively. It rejects missing or duplicate
candidates and refuses to silently rebind IDs to different paths. It opens all
three native parsers during library scanning, and reads the hair library's
actual image count for the Hum frame lookup. The scene currently draws the
base body only; the registry and builder are ready for the later UI-driven
hair/weapon feature selections. Unit tests cover canonical path resolution,
ambiguous files, and case-insensitive Data directory matching.


### Single-character appearance controls

The Hum preview UI now exposes one actor's sex, dress, weapon, and hair-feature
selectors. Option ranges are derived from the actual image counts of the three
opened Data libraries (600 images per Hum frame set), and are constrained to
the built-in Delphi library ranges. Weapon value 0 and hair feature 0 mean no
weapon/no hair. External Graphics/Human and Graphics/Weapon variants are not
offered until their separate WIL/WIX files are explicitly resolved and opened.


### Delphi external equipment libraries

The Delphi lookup paths are confirmed by `Share.pas` and `ClMain.pas`:
`Graphics/Human/{FileIdx}.wil` for body variants with FileIdx >= 50, and
`Graphics/Weapon/{FileIdx}.wil` for weapon variants with FileIdx >= 100.
The preview now discovers only numeric WIL/WIX pairs in those exact Graphics
subdirectories, exposes corresponding feature values in the single-actor
selectors, and opens the selected external parser on the worker thread. External
native IDs use disjoint stable ranges (10,000+FileIdx for Human and
20,000+FileIdx for Weapon), so the base Data library IDs are never rebound.
Unavailable or ambiguous external files remain absent from the scene rather
than falling back to a different WIL.


The shared body library `Data/Hum.wil` is mandatory for actor preview;
`Data/Hair.wil` and `Data/Weapon.wil` are optional components. If either
optional WIL/WIX pair is absent or rejected by the native parser, body preview
remains available and only that component's selector is reduced to its
available alternatives. This avoids making a valid base Hum installation
unusable because an optional appearance library is missing.


### Hum actor texture pinning

`HumActorSceneRenderer` now pins the current actor-part textures through the
multi-library cache. When the animation advances, it preloads the new body's,
hair's, and weapon's current frames on the GL thread, then releases frames no
longer used. The cache therefore reuses GPU textures across draws instead of
decoding every Hum component on every render. EGL surface/context recreation
and library switching invalidate the renderer's local pin set together with
the underlying GL texture cache.


### Optional component rendering behavior

The actor renderer requires a valid BODY part, but missing optional HAIR or
WEAPON library bindings no longer cancel the entire actor draw. The builder
continues to report missing library keys for diagnostics; the renderer draws
the available body and any available components. A scene without BODY remains
non-renderable even if an optional component happened to resolve.


### Source-derived Hum effect frame addressing

`HumEffectFrameResolver` records the two HumActor effects whose addressing
and timing are explicit in the pinned Delphi source:

- Weapon-break effect: `Magic.wil`, base 3750, eight directions with a
  ten-index stride, five frames, independently advanced every 120 ms.
- Hit effect: `GetEffectBase(number - 1, 1)`, then direction stride 10 and
  the actor action's frame offset. The active five-entry hit base table is
  `800, 1410, 1700, 3480, 3390`; hit numbers 6 and 7 select `Magic2.wil`
  with base zero, matching the Delphi selector branch.

Source: `GameOfMir/MirClient/Actor.pas` (fixed commit
`98711dad31567d9a7e272956f6c5a2487000848`), constants near line 31,
`THumActor.Run` near lines 3554-3585, and `THumActor.DrawChr` near
lines 3938-3960; `GameOfMir/MirClient/magiceff.pas`, `GetEffectBase`
near lines 334-401. These are frame-addressing rules only; effect activation,
resource binding and compositing are still separate integration work.
