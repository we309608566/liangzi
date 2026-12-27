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
HumActorSceneBuilder, HumActorSceneRenderer, and HumActorEffectSceneBuilder. The builder
requires explicit libraryKey-to-ID bindings and reports missing libraries instead of
guessing filenames or silently redirecting resources. Renderer adapters must run on the
GLSurfaceView renderer thread.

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

## Hum effect frame addressing and composition

`HumEffectFrameResolver` records the two HumActor effects whose addressing
and timing are explicit in the pinned Delphi source:

- Weapon-break effect: `Magic.wil`, base 3750, eight directions with a
  ten-index stride, five frames, independently advanced every 120 ms.
- Hit effect: `GetEffectBase(number - 1, 1)`, then direction stride 10 and
  the actor action's frame offset. The active five-entry hit base table is
  `800, 1410, 1700, 3480, 3390`; hit numbers 6 and 7 select `Magic2.wil`
  with base zero in the Delphi selector branch.

`HumActorEffectSceneBuilder` appends the hit overlay and then weapon-break
overlay after the base actor parts, matching `THumActor.DrawChr`. Its inputs
are explicit active state: the caller supplies the actual hit-action enum and
action-frame offset, or the current active weapon-break frame. It does not infer
activation from UI action labels. Delphi `CalcActorFrame` enables hit effects
only for `SM_POWERHIT`, `SM_LONGHIT`, `SM_WIDEHIT`, `SM_FIREHIT`,
`SM_CRSHIT`, and `SM_TWINHIT`, assigning effect numbers 1, 2, 3, 4, 6,
and 7 respectively; action completion clears the hit-effect flag.

`HumWeaponBreakClock` mirrors `DoWeaponBreakEffect` and `THumActor.Run`:
activation resets the frame to zero but preserves the existing last-tick value;
the clock advances only when elapsed time is strictly greater than 120ms, and
the overlay becomes inactive after the fifth increment. This preserves the
original timer behavior instead of substituting a fixed 120ms scheduler.

Source: `GameOfMir/MirClient/Actor.pas` at fixed commit
`98711dad31567d9a7e272956f6c5a2487000848`: `CalcActorFrame` near lines
3318-3356 and action completion near 3650; `THumActor.Run` near lines
3552-3585; `THumActor.DrawChr` near lines 3938-3960. `GameOfMir/MirClient/magiceff.pas`,
`GetEffectBase` near lines 334-401. The Delphi source also establishes the draw placement: the base weapon/body/hair passes are drawn first (with weapon position selected by WORDER), then other actor overlays such as wings and bubble defence, then the active spell overlay, then the hit overlay, and finally the weapon-break overlay. Both hit and weapon-break overlays use the same actor draw origin (`dx`, `dy`) plus their own decoded sprite `ax`/`ay` offsets and the actor shift. The Android preview currently composes the base Hum parts followed by hit and weapon-break overlays in that verified relative order, with all parts sent through one actor origin so the native renderer applies each frame's own Delphi offsets. Spell overlays, wings, bubble defence, and other independent effects are not yet part of this Hum preview scene. The actual game combat/network event source remains follow-up work; the current Android buttons are explicit diagnostic triggers only.


## Runtime integration in the Android preview

`HumActorEffectRuntime` is the event-driven state holder for the two Hum effects.
The MainActivity preview now composes its snapshot into the Hum scene on the GL
renderer thread. It does not infer effects from action names or raw WIL indices.

The Hum-only preview row exposes two explicit diagnostic controls:
- `受击层测试` starts/stops a POWER_HIT overlay preview; while the selected action
  group plays, its relative frame position is supplied to the hit-effect resolver.
- `武器破碎测试` sends the explicit weapon-break event and advances its independent
  120ms clock through the existing Choreographer update loop.

Changing action groups ends the hit preview. Weapon-break continues independently
until its five-frame clock completes. Pausing the actor animation does not pause an
active effect; the frame callback remains alive only while the actor animation or
an effect is active. Switching away from the Hum library clears the preview effect
state. These controls are diagnostic triggers, not a claim that a game network or
combat-event source has been connected.

`HumActorSceneRenderer` pins the base and overlay frame set together and releases
obsolete frame pins on subsequent renders. The Magic/Magic2 library IDs are taken
from the explicit Hum library registry map; a missing optional effect library
suppresses only its own overlay.


## Hum wing/effect source lookup

The pinned Delphi source distinguishes two additional shared libraries: Share.pas names Data/HumEffect.wil as HUMWINGIMAGESFILE and Data/Effect.wil as EFFECTIMAGEFILE. They are not interchangeable with Magic.wil or Magic2.wil. The registry now treats both as optional, independent libraries with stable native IDs 6 (WHumWingImages) and 7 (WEffectImg). Their absence does not affect the mandatory body renderer.

THumActor.CalcActorFrame decodes m_btEffect from Effectfeature(m_nFeatureEx). The wing resource offset is 352 for feature 50; otherwise it is (m_btEffect - 1) * 600. In LoadSurface / DefaultMotion, feature 50 uses WEffectImg with 20 frames and a 100ms independent tick, while other nonzero effect features use WHumWingImages: for actor frames below 64 the lookup is offset + direction * 8 + wingFrame (eight wing frames); at actor frames 64 and above it is offset + currentFrame. The ordinary wing tick uses the actor's current frame time. In DrawChr, directions 3, 4, and 5 place the wing pass behind the base weapon/body/hair passes; directions 0, 1, 2, 6, and 7 place it after those base passes. The special feature-50 path is drawn as a blended overlay after the base parts.

This change registers these two exact source-backed resource libraries and adds a pure frame resolver with tests. It deliberately does not yet render wings: the feature-50 animation has a separate 20-frame clock and special toggle state, and the Delphi draw path has blend/boFlag-dependent passes. The next implementation step is to preserve those semantics in a dedicated runtime and scene builder rather than append every wing as a generic front overlay.


## Wing animation clock

`HumWingAnimationClock` preserves the two timing branches in
`THumActor.DefaultMotion` (also repeated in `LoadSurface`):

- `Effectfeature == 50`: only while actor frame <= 536; advance after strictly
  more than 100ms; frame 0..19; on wrap, toggle the source `m_bo2D0` bit and
  return to frame zero. The source field is retained as data only; this revision
  does not invent a rendering meaning for it.
- Other nonzero effect features: only while actor frame < 64; advance after
  strictly more than the actor's current `m_dwFrameTime`; frame 0..7 and wrap.
  At actor frame >= 64, the image is indexed by the actor's current frame and
  this wing counter does not advance.

The clock accepts the caller's current actor frame, actor frame interval, and
monotonic time. It does not own actor state transitions or infer Effectfeature.
The same source `m_dwFrameTick` is shared by these branches and initialized in
`THumActor.Create`; callers must seed the state from that lifecycle rather than
silently resetting it on every action change.

## Bubble-defence overlay

`HumBubbleShieldResolver` records the exact `THumActor.DrawChr` selection:
the state bit `STATE_BUBBLEDEFENCEUP` gates visibility. During
`SM_STRUCK`, while `m_nCurBubbleStruck < 3`, use
`MAGBUBBLESTRUCKBASE + m_nCurBubbleStruck` (base 3900). Otherwise use
`MAGBUBBLEBASE + (m_nGenAniCount mod 3)` (base 3890). Both come from
`WMagicImages` and are blended at the actor origin plus the decoded sprite
offset. The actor Run loop advances `m_nGenAniCount` and
`m_nCurBubbleStruck` when elapsed time is strictly greater than 120ms.
The resolver only computes the frame; it does not activate the state bit or
simulate that shared actor counter.


## Bubble-defence animation counters

`HumGeneralEffectClock` mirrors the `THumActor.Run` counter branch. When
elapsed time is strictly greater than 120ms, it updates the general animation
counter (wrapping to zero only after it exceeds 100000) and increments the
bubble-struck counter. Entering `SM_STRUCK` resets the bubble-struck counter
to zero and resets its tick origin to the action-entry time; it does not reset
the general animation counter. This clock remains a pure state helper: the
runtime must feed it the actor lifecycle events and use the snapshot with
`HumBubbleShieldResolver`.
