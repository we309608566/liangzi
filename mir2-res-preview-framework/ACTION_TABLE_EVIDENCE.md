# Hum action table evidence

## Source priority

1. **Highest priority:** `we309608566/mir2-applem2`, branch `master`, pinned source commit `357777f8aaa35f3fb519d33e0105e5d6299e0ef1`.
   - `GameOfMir/MirClient/Actor.pas`: Hum/monster action records, `GetRaceByPM`, `GetOffset`, `WORDER`, actor frame indexing and draw layers.
   - `GameOfMir/MirClient/MShare.pas`: `GetMonImg`, `GetWHumImg`, `GetWWeaponImg`.
   - `GameOfMir/MirClient/AxeMon.pas`: monster action state transitions and direction-slot use.
   - `GameOfMir/MirClient/magiceff.pas`: `GetEffectBase` and effect timing.
   - `GameOfMir/WIL/wmM2Def.pas`, `wmM2Zip.pas`: WIL/WIX parsing and image decode behavior.
2. Original client repository: `we309608566/mir2`.
3. Auxiliary comparison repositories: `we309608566/mir2-heroes`, `pyq0109/mirgo`, and `lzxsz/MIR2`.

When repositories disagree, the higher-priority source wins. The previous `lzxsz/MIR2` references are no longer the source of truth for monster MA tables, Appr library dispatch, offsets, or WORDER. The Android implementation preserves source provenance and leaves filenames or protocol mappings unresolved when the primary source does not prove them.

## Port-verified actions

| Action | start | frame | skip | ftime ms | Source |
|---|---:|---:|---:|---:|---|
| Stand | 0 | 4 | 4 | 200 | Android port |
| Walk | 64 | 6 | 2 | 120 | Android port |
| Run | 64 | 6 | 2 | 72 | Android port |

The Android port uses a Hum base index of 1200 and an 8-slot direction stride. skip = 8 - frame for these three actions. Animation advancement uses elapsed action time; Choreographer/Swappy only schedule and pace presentation.

This intentionally differs from the original Delphi table for Walk and Run. The port values win:
- Delphi Walk: start=64, frame=6, skip=2, ftime=90.
- Delphi Run: start=128, frame=6, skip=2, ftime=120.
- Android port Run uses start=64, ftime=72; this is the value used by the preview.

## Original Delphi baseline actions not implemented in the Android port

| Action | start | frame | skip | ftime ms | useTick |
|---|---:|---:|---:|---:|---:|
| RushLeft | 128 | 3 | 5 | 120 | 3 |
| RushRight | 131 | 3 | 5 | 120 | 3 |
| WarMode | 192 | 1 | 0 | 200 | 0 |
| Hit | 200 | 6 | 2 | 85 | 0 |
| HeavyHit | 264 | 6 | 2 | 90 | 0 |
| BigHit | 328 | 8 | 0 | 70 | 0 |
| Spell | 392 | 6 | 2 | 60 | 0 |
| Sitdown | 456 | 2 | 0 | 300 | 0 |
| Struck | 472 | 3 | 5 | 70 | 0 |
| Die | 536 | 4 | 4 | 120 | 0 |

These entries are labeled 原版基线 in the action selector. They are not described as verified by the anniversary Android port.

ActFireHitReady is present in the Delphi HA record (start=192, frame=6, skip=4, ftime=70), but its SM_READYFIREHIT execution branch is commented out in the pinned source. It is therefore not exposed as a playable preview action.

## Client/server simulation boundary

GameScheduler sends SELECT_ENTITY(row), PLAY_ACTION(action), SET_MONSTER_DIRECTION(0..3), and SPAWN_FIXED_MAGIC_EFFECT(type, mapX, mapY) business commands. It never sends a WIL index, frame number, frame timing, direction stride, or decoded bitmap. MirActionResolver, MonsterActionResolver, and FixedMagicEffectResolver on the client resolve local action/effect data. The 0..3 monster direction is retained as business state; its conversion to an original 0..7 direction slot remains unresolved.

## Not yet verified

- The anniversary Android port currently has no monster action table or Race→MA implementation. Monster action data below is explicitly an original-Delphi fallback; the server 0..3 direction-to-original 0..7 slot mapping remains unresolved.
- Weapon/equipment layers and their per-frame ordering require source evidence from the higher-priority Android port or the pinned Delphi source.
- The 16-bit WIL decoder supports little-endian RGB565 and is validated against a real Weapon3 frame fixture from the anniversary client; other 16-bit encodings remain unsupported.


## Primary-source monster action mapping

`MonsterActionResolver.kt` is generated from the full primary-source `Actor.pas`:
- 110 unique `TMonsterAction` records (MA9 through MA119, excluding absent IDs) are preserved for the seven common actions: Stand, Walk, Attack, Critical, Struck, Die, Death.
- `GetRaceByPM(race, Appr)` dispatch is copied, including all special Appr overrides for Race 10, 19, 23, 45, 47, 50, 85 and 86. Race 50 is an NPC path and is not enabled by the monster preview UI.
- `ActAttack2` through `ActAttack5` exist in selected MA records but are not yet exposed in the current seven-action preview UI.
- Zero-frame actions remain source data and do not yield a frame index. No unknown Race is assigned a synthetic table.

The direction frame formula is `start + directionSlot × (frame + skip) + frameInAction`. The preview only accepts an explicit original direction slot 0..7. The simulated server command still retains its independent 0..3 direction domain; no conversion is inferred.

## Original-client fixed-position Magic effects

`ClMain.pas:6705–6710` in the original Delphi repository creates four `TNormalDrawEffect` cases:

| Business type | Original-repo library | Frame start | Frame count | Frame interval | Blend | Android status |
|---:|---|---:|---:|---:|---|---|
| 0 | `WMon14Img` (`Data/Mon14.wil`, `ClMain.dfm`) | 410 | 6 | 120 ms | false | Data/Mon14.wil/.WIX path confirmed by high-priority anniversary repo; UI enabled only when local pair exists |
| 1 | `WMon14Img` (`Data/Mon14.wil`, `ClMain.dfm`) | 410 | 6 | 120 ms | false | Resolver recorded; UI gated pending high-priority anniversary-port confirmation/sample |
| 2 | `g_WMagic2Images` (`Magic2.wil`) | 670 | 10 | 150 ms | false | Integrated fixed-position preview |
| 3 | `g_WMagic2Images` (`Magic2.wil`) | 690 | 10 | 150 ms | false | Integrated fixed-position preview |

The high-priority anniversary Android repository `we309608566/mir2` contains `Data/Mon14.wil` as a Git LFS object (12,226,640 bytes, SHA-256 `18c277042a2d84cd4b002ebe67b1434565e68cbabd5998490153e2bc7d3aaeb2`) and `Data/Mon14.WIX` (3,168 bytes, 780 entries). It also contains `Data/Mon12.wil` as a Git LFS object (26,538,688 bytes, SHA-256 `14451b341cd6f2c39d8b1b4d4e420f8f14f6b1d36457bd5b9ca60309de3af2c8`) and `Data/Mon12.WIX` (14,488 bytes, 3,610 entries). The Resource Inspection Bundle used for frame payload analysis did not include these two WIL binaries, so their pixel payloads are not sample-validated; however, their high-priority Data filenames and WIX index counts are confirmed. The UI now resolves these exact Data names and enables the corresponding fixed effects only when the user's local WIL/WIX pair is present and the requested frame range fits. The anniversary sample bundle contains `Data/Magic2.wil` (35,211,148 bytes, SHA-256 `f4fbfeb5bc02710d5566d2d2b03856291fd583526f5efa3e2d3465fd26b0e86c`) and `Data/Magic2.WIX` (5,688 bytes, SHA-256 `bc7c22bbf036796eb0b03a68f802e177acb661436ee052cfb558adbaefbab265`), with 1,410 frames. Physical-offset validation confirms all frames in 670–679 and 690–699 have valid non-empty headers and pixel payloads within their next physical record boundary; sampled dimensions include 60×82 (670), 200×170 (679), and 140×142 (690/699). The anniversary sample bundle does not contain `Mon14.wil/.wix`, so types 0/1 remain gated.

`TNormalDrawEffect.Create` sets `start=0`, `frame=nX`, and `NextFrameTime=frmTime`; `Run` advances only when `GetTickCount - steptime > NextFrameTime` (strict greater-than), one frame per tick, and ends after `frame` frames. `MagicEntity` preserves the stateful tick boundary. `DrawEff` uses the supplied fixed map coordinate and WIL px/py offsets. No flight, movement, collision, target tracking, or invented timing for other IDs is added.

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


## Original-client Magic/Magic2 base lookup

MagicEffectResolver.kt ports the pinned GetEffectBase(mag, mtype) lookup from magiceff.pas:
- mtype 0 selects Magic2 for mag IDs 8, 27, 33–35, 37–39, and 41–48; other IDs select Magic.
- mtype 1 selects Magic for hit IDs 0–4 using HitEffectBase [800, 1410, 1700, 3480, 3390], and Magic2 for IDs 5 and above with base 0.
- The original EffectBase[0..30] values are embedded exactly. IDs outside that array keep the source's zero base rather than receiving an inferred offset.

This resolver returns only library and base frame. It deliberately does not invent frame count, frame time, target tracking, flight path, collision, or render layer. Those require the corresponding original effect-class branch and a verified asset pair before playback can be enabled.


## Fixed-position MagicEntity subset

MagicEntity.kt models only the original TNormalDrawEffect fixed-position call sites:
- ClMain nType 0/1: WMon14Img base 410, 6 frames, 120 ms, non-blended.
- ClMain nType 2: g_WMagic2Images base 670, 10 frames, 150 ms, non-blended.
- ClMain nType 3: g_WMagic2Images base 690, 10 frames, 150 ms, non-blended.
- AxeMon death: WMon12Img base 1420, 20 frames, actor-supplied ftime, blended.

MagicEntity advances from elapsed time and ends after one sequence. It has fixed map coordinates only. The high-priority anniversary repository confirms `Data/Mon14.wil/.WIX` and `Data/Mon12.wil/.WIX`; local playback remains gated on the actual user's pair and index range. The sample artifact lacks the two WIL binaries, so pixel payloads remain unvalidated. Flying Magic effects and target-following/collision behavior remain out of this fixed-position subset.


## Primary-source monster asset selection and frame offsets

`MonsterAssetResolver.kt` follows the active primary-source path `TActor.LoadSurface → MShare.GetMonImg(m_wAppearance)`:
- `nUnit = Appr div 10 + 1`.
- `nUnit 111..151` selects `g_WRideImages`.
- `nUnit 81`: Appr final digit 0..2 selects `g_WDragonImages`; digit 8 selects `g_WNpcs[1]`; other digits select `g_WNpcs[0]`.
- `nUnit 82` selects `g_WKuLouImages`.
- `nUnit 91`: final digit 0..3 selects `g_WEffectImages`; other digits select `g_WMons[34]`.
- Other in-range units select `g_WMons[nUnit]`; the source function's default is `g_WMons[1]`. The exact `MONSCOUNT` bound and the filename bindings for Ride/NPC/KuLou and higher-numbered WMon components are not yet proven by the source inventory, so these remain symbolic and are not silently redirected to a guessed WIL path.
- Verified filename pairs are surfaced for the observed `Data/Mon1..Mon30.wil`, `Data/Dragon.wil`, and `Data/Effect.wil` names only.

`Actor.GetOffset(Appr)` is now ported across all explicit source branches, including the later 32..56, 80, 81, 90, 100 and 110..150 ranges. For unlisted positions inside a special case the source returns zero; the function-level default remains `(Appr mod 10) × 360`. The active actor path selects the image component from Appr, not from DB `RaceImg`; Race separately selects the MA action record.

## Original frame-clock boundary

The original Delphi client uses a strict greater-than time boundary, not a greater-than-or-equal boundary:
- `Actor.pas` actor frame progression checks `GetTickCount - m_dwStartTime > m_dwFrameTimetime`, advances one frame, then resets `m_dwStartTime := GetTickCount`.
- `AxeMon.pas` monster Run implementations use the same strict comparison and reset behavior.
- `magiceff.pas` `TNormalDrawEffect.Run` checks `GetTickCount - steptime > NextFrameTime`, advances one frame, then resets `steptime := GetTickCount`.

Android `OriginalFrameClock` follows that strict boundary. Hum and monster previews advance at most one frame per due callback and reset their action timestamp to the current monotonic tick. `MagicEntity` retains per-entity frame/tick state and also advances one frame per due call. Choreographer is only the redraw scheduler; it does not define the animation frame number.


## NPC race 50 is not part of the monster body preview path

The original Actor.pas separates TNpcActor.CalcActorFrame from the monster TActor path. TNpcActor applies `m_btDir := m_btDir mod 3` and obtains its body base through `GetNpcOffset`, not `GetOffset`. Race 50 also has appearance-specific NPC effects. Therefore race 50 is excluded from MonsterPreviewResolver and the monster one-shot UI; it must be implemented later as a distinct NPC renderer. The monster direction selector remains a diagnostic original 0..7 slot and is not a conversion from the server's 0..3 domain.
