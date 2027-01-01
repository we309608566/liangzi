# Hum action table evidence

## Source priority

1. **Highest priority:** the 10th-anniversary Android client port, `we309608566/mir2`, branch `main`.
   - `android/app/src/main/java/com/mir2/android/MirMapRenderer.kt`: Hum idle/walk frame index and elapsed-time animation.
   - `android/app/src/main/java/com/mir2/android/VirtualJoystick.kt`: eight-direction input mapping and authoritative walk/run animation intervals.
   - `android/app/src/main/java/com/mir2/android/WilLibrary.kt`: client WIL/WIX header, palette and pixel-format implementation (binary sample checks in `WIL_FORMAT_VALIDATION.md` resolve its row-stride mismatch).
2. **Second priority:** original client repository `we309608566/mir2-applem2`, branch `master`, pinned source commit `357777f8aaa35f3fb519d33e0105e5d6299e0ef1`.
   - `GameOfMir/MirClient/Actor.pas`: fallback Hum/monster action records, `GetRaceByPM`, `GetOffset`, `WORDER`, actor frame indexing and draw layers.
   - `GameOfMir/MirClient/MShare.pas`: `GetMonImg`, `GetWHumImg`, `GetWWeaponImg`.
   - `GameOfMir/MirClient/AxeMon.pas`: monster action state transitions and direction-slot use.
   - `GameOfMir/MirClient/magiceff.pas`: `GetEffectBase` and effect timing.
   - `GameOfMir/WIL/wmM2Def.pas`, `wmM2Zip.pas`: original WIL/WIX parsing and image decode references.
3. Auxiliary comparison repositories: `we309608566/mir2-heroes`, `pyq0109/mirgo`, and `lzxsz/MIR2`.

When repositories disagree, the Android port wins. Original-client values are fallback only for behavior the Android port does not implement. Filenames, mappings and protocol conversions remain unresolved unless the higher-priority source or verified client data proves them.

## Hum action records with source precedence

`MirActionResolver.kt` uses the Android port for its implemented Hum idle/walk/run subset. It uses the original client only for additional action states absent from the Android port.

| Action | start | frame | skip | ftime ms | useTick | source |
|---|---:|---:|---:|---:|---:|---|
| Stand | 0 | 4 | 4 | 200 | — | Android port |
| Walk | 64 | 6 | 2 | 120 | — | Android port |
| Run | 64 | 6 | 2 | 72 | — | Android port |
| RushLeft | 128 | 3 | 5 | 120 | 3 | Original client fallback |
| RushRight | 131 | 3 | 5 | 120 | 3 | Original client fallback |
| WarMode | 192 | 1 | 0 | 200 | 0 | Original client fallback |
| Hit | 200 | 6 | 2 | 85 | 0 | Original client fallback |
| HeavyHit | 264 | 6 | 2 | 90 | 0 | Original client fallback |
| BigHit | 328 | 8 | 0 | 70 | 0 | Original client fallback |
| Spell | 392 | 6 | 2 | 60 | 0 | Original client fallback |
| Sitdown | 456 | 2 | 0 | 300 | 0 | Original client fallback |
| Struck | 472 | 3 | 5 | 70 | 0 | Original client fallback |
| Die | 536 | 4 | 4 | 120 | 0 | Original client fallback |

The action frame index is relative to a 600-frame dress set:
`start + direction × (frame + skip) + frameInAction`.
`GetWHumImg` adds `600 × dress` when it resolves the WIL index. No extra 1200-frame bias is applied in the action resolver. The preview's default dress selector may display dress slot 2, whose actual WIL offset is 1200, but this is a dress offset, not an action-table base.

`ActFireHitReady` is present in the HA record but the corresponding `SM_READYFIREHIT` execution branch is commented out in the pinned source, so it is not exposed as a playable action. Other special HA records used by extended client states remain outside the current action selector until their exact business-state mapping is implemented.

## Client/server simulation boundary

GameScheduler sends SELECT_ENTITY(row), PLAY_ACTION(action), SET_MONSTER_DIRECTION(0..3), and SPAWN_FIXED_MAGIC_EFFECT(type, mapX, mapY) business commands. It never sends a WIL index, frame number, frame timing, direction stride, or decoded bitmap. MirActionResolver, MonsterActionResolver, and FixedMagicEffectResolver on the client resolve local action/effect data. The 0..3 monster direction is retained as business state; its conversion to an original 0..7 direction slot remains unresolved.

## Not yet verified

- The anniversary Android port currently has no monster action table or Race→MA implementation. Monster action data below is explicitly an original-Delphi fallback; the server 0..3 direction-to-original 0..7 slot mapping remains unresolved.
- Weapon/equipment layers and their per-frame ordering require source evidence from the higher-priority Android port or the pinned Delphi source.
- The 16-bit WIL decoder supports little-endian RGB565 and is validated against a real Weapon3 frame fixture from the anniversary client; other 16-bit encodings remain unsupported.


## Original-client monster action mapping (fallback; Android port has no monster action path)

`MonsterActionResolver.kt` is generated from the full primary-source `Actor.pas`:
- 110 unique `TMonsterAction` records (MA9 through MA119, excluding absent IDs) are preserved for the seven common actions: Stand, Walk, Attack, Critical, Struck, Die, Death.
- `GetRaceByPM(race, Appr)` dispatch is copied, including all special Appr overrides for Race 10, 19, 23, 45, 47, 50, 85 and 86. Race 50 is an NPC path and is not enabled by the monster preview UI.
- `ActAttack2` through `ActAttack5` exist in selected MA records but are not yet exposed in the current seven-action preview UI.
- Zero-frame actions remain source data and do not yield a frame index. No unknown Race is assigned a synthetic table.

The direction frame formula is `start + directionSlot × (frame + skip) + frameInAction`. The preview only accepts an explicit original direction slot 0..7. The simulated server command still retains its independent 0..3 direction domain; no conversion is inferred.

## Original-client fixed-position Magic effect call sites

Second-priority original-client source: `we309608566/mir2-applem2`, `GameOfMir/MirClient/ClMain.pas`, commit `357777f8aaa35f3fb519d33e0105e5d6299e0ef1`, the `case nType` branch around lines 12639–12645.

| nType | Source call | Frame start | Count | Interval | Blend | Preview |
|---:|---|---:|---:|---:|---|---|
| 0 | No effect call (empty branch) | — | — | — | — | Disabled |
| 1 | `g_WMons[14]` | 410 | 6 | 120 ms | false | Enabled only with verified Mon14 pair |
| 2 | `g_WMagic2Images` | 670 | 10 | 150 ms | false | Enabled only with verified Magic2 pair |
| 3 | `g_WMagic2Images` | 690 | 10 | 150 ms | false | Enabled only with verified Magic2 pair |

The original `TNormalDrawEffect` constructor sets start=0, frame=nX and `NextFrameTime=frmTime`; `Run` advances one frame only when the elapsed tick is strictly greater than the interval, then resets the tick. This is a fixed-position subset only.

## Original-client monster direction domain

`AxeMon.pas` checks `m_btDir in [0..7]` and computes action frame starts as `start + m_btDir × (frame + skip)` (e.g. the stand/walk/attack paths). This proves the Delphi client actor's direction domain is eight slots. It does **not** prove how the simulated server's 0..3 direction values map to those eight client slots, nor whether every target monster WIL exposes all eight. `GameScheduler` therefore retains the agreed 0..3 business-direction domain and does not invent a 0..7 conversion; the preview's raw direction slot remains diagnostic until an authoritative mapping sample is found.

## Original-client Hum dress/body indexing

`THumActor` sets `m_nBodyOffset = 600 × m_btDress`; `GetWHumImg` reads the base `Data/Hum.wil` at `600 × Dress + currentHumFrame` while `(Dress - sex) / 2 < 50`. The real Hum.WIX sample contains 14,400 entries, giving 24 complete 600-frame dress slots. The preview derives the dress selector range from Hum.WIX and uses `HumLayerResolver.bodyFrameIndex`; the default selector starts at dress slot 2, matching the previous preview baseline, but all available slots can be selected. No human dress names are inferred from slot numbers.


## Original-client hair layer indexing

`THumActor.CalcActorFrame` / `LoadSurface` in the pinned `Actor.pas` computes `hairCount = HairImageCount / 600 / 2`, clamps the selected hair style, disables hair for style 0, then uses `hairOffset = 600 × (hairStyle × 2 + sex)`. The hair frame is `hairOffset + currentHumFrame` (the Hum body library offset 1200 is not added to the hair index). `HumLayerResolver` implements this exact formula; the preview derives hair style count from the actual Hair.WIX index count and exposes style and sex selectors. Real Hair.WIL/WIX validation confirms 3,600 entries, i.e. three styles by the original formula.


## Original-client weapon draw order

WeaponLayerOrder.kt contains the exact WORDER[sex, humFrame] table from Actor.pas: two rows, 600 entries each, values 0 or 1.

- 0: draw weapon before the body.
- 1: draw weapon after body and hair.
- The table differs by sex at exactly Hum frame 192; all other entries in the two 600-entry rows match.

The original `GetWWeaponImg` implementation in `ClMain.pas` computes `FileIdx = (Weapon - sex) / 2`. For FileIdx below 100 it reads frame `600 × Weapon + currentHumFrame` from the base weapon image set; otherwise it uses `WeaponImageDir + FileIdx + '.wil'` and reads frame `600 × sex + currentHumFrame`. `Share.pas:61` defines `WEAPONIMAGESFILE = 'Data\\Weapon.wil'`; `ClMain.pas:25` defines `WeaponImageDir = '.\\Graphics\\Weapon\\'`. Both source paths are relative to the same client root (`Data\\Weapon.wil` and `Graphics\\Weapon\\`); the Android project maps that root to the parent of its fixed `/storage/emulated/0/mir2/Data` directory and scans only the source-defined `Graphics/Weapon` folder for numeric WIL/WIX pairs. `WeaponAssetResolver` constructs `Graphics/Weapon/{FileIdx}.wil` only for FileIdx ≥ 100, and the UI exposes a dynamic feature only when its sex-specific 600-frame slot is present. No numeric dynamic weapon pairs were included in the downloaded sample bundle, so the code path is source-derived but not yet validated against an actual dynamic file. The ten-anniversary Data sample's base Weapon.wil contains exactly 45,600 frames (76 × 600), matching the base feature indexing. The UI exposes only base feature slots whose parity matches the selected sex, consistent with `FileIdx = (Weapon - sex) / 2`; the base slots 0 and 1 are not drawn by the original actor path (`m_btWeapon >= 2`).


## Original-client GetEffectBase dispatch (fallback)

`MagicEffectResolver.kt` follows `we309608566/mir2-applem2` `magiceff.pas:GetEffectBase` at commit `357777f8aaa35f3fb519d33e0105e5d6299e0ef1`.
- The full `EffectBase[0..58]` and `HitEffectBase[0..8]` arrays are copied exactly from that source.
- mtype 0 includes Magic2, Magic6, Magic7, Magic10, Magic99, Magic, CboEffect, Dragon, and specific `g_WMons[21/22]` branches; it is not a two-library Magic/Magic2 switch.
- mtype 1 preserves the source-specific hit-library branches and base values, including conditional Magic7 availability, Magic4/5/6, Magic2, Magic99, Main99 and Magic.
- mtype 2 resolves the CboEffect branches, with mag 8 selecting Magic6 frame 510.
- `MAGICEX_AMYOUNSUL=101` and `MAGICEX_AMYOUNSULGROUP=102` are defined in `GameOfMir/Common/Grobal2.pas`; the GetEffectBase cases therefore correspond to mag 100 and 101, both Magic99 frame 588.
- mtype 0 mag 80 and 81 depend on the local player's map coordinates. The resolver requires those coordinates and returns no result when missing; it does not invent a base. mag 82 and 89 use Dragon bases 180 and 350.

The resolver returns only source library component and base frame. It deliberately does not invent frame count, frame time, target tracking, flight path, collision, or render layer. Component names whose Data filename has not been verified remain symbolic (for example `@g_WMagic7Images`) and cannot be matched to an unrelated file.

## Fixed-position MagicEntity subset

`MagicEntity.kt` models only verified `TNormalDrawEffect` call sites:
- `ClMain.pas` type 0 is empty and creates no effect.
- ClMain type 1: `g_WMons[14]`, base 410, 6 frames, 120 ms, non-blended.
- ClMain type 2: `g_WMagic2Images`, base 670, 10 frames, 150 ms, non-blended.
- ClMain type 3: `g_WMagic2Images`, base 690, 10 frames, 150 ms, non-blended.
- `AxeMon.pas` `TFlyingSpider.CalcActorFrame` death call: `g_WMons[12]`, base 1420, 20 frames, actor-supplied `m_dwFrameTime`, blended.

The ClMain subset uses fixed map coordinates only. `TNormalDrawEffect.Run` advances one frame only when `GetTickCount - steptime > NextFrameTime`, then resets the tick to the current time. Flying effects, movement, collision, target tracking, and other Magic IDs remain outside this subset.

## Frame-clock precedence

The highest-priority Android port's Hum renderer uses elapsed-time accumulation:
- `MirMapRenderer.drawPlayer()` computes `steps = elapsed / frameDuration`, advances by all complete steps, and retains the accumulated frame timestamp.
- `VirtualJoystick.WalkRunState` supplies 120 ms walk and 72 ms run animation intervals; idle is 200 ms.

Android `PortFrameClock` follows that behavior for the port-implemented Hum idle/walk/run subset. It advances at the exact elapsed boundary and catches up missed intervals without using Choreographer callback count.

For behavior absent from the Android port, the second-priority original Delphi client uses a strict greater-than boundary:
- `Actor.pas` actor frame progression checks `GetTickCount - m_dwStartTime > m_dwFrameTimetime`, advances one frame, then resets `m_dwStartTime := GetTickCount`.
- `AxeMon.pas` monster Run implementations use the same strict comparison and reset behavior.
- `magiceff.pas` `TNormalDrawEffect.Run` checks `GetTickCount - steptime > NextFrameTime`, advances one frame, then resets `steptime := GetTickCount`.

Android `OriginalFrameClock` follows this strict boundary for original-client fallback Hum actions, monster actions and fixed Magic effects. Choreographer is only the redraw scheduler; it does not define the animation frame number.


## NPC race 50 is not part of the monster body preview path

The original Actor.pas separates TNpcActor.CalcActorFrame from the monster TActor path. TNpcActor applies `m_btDir := m_btDir mod 3` and obtains its body base through `GetNpcOffset`, not `GetOffset`. Race 50 also has appearance-specific NPC effects. Therefore race 50 is excluded from MonsterPreviewResolver and the monster one-shot UI; it must be implemented later as a distinct NPC renderer. The monster direction selector remains a diagnostic original 0..7 slot and is not a conversion from the server's 0..3 domain.
