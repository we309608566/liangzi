# Hum action table evidence

## Source priority

1. Anniversary Android port: we309608566/mir2
   - android/app/src/main/java/com/mir2/android/MirMapRenderer.kt
     commit ccee27707a699b9076df0f1fcd276911420acd0f
   - android/app/src/main/java/com/mir2/android/VirtualJoystick.kt
     commit 06297bdd29d12c27d25927839ec40348b7d47687
2. Original Delphi client: lzxsz/MIR2
   - GameOfMir/MirClient/Actor.pas
   - pinned commit 98711dad31567d9a7e272956f6c5a2487000848

The Android port is authoritative when it defines an action. The original Delphi table fills actions not implemented by the Android port; those entries remain visibly tagged as original-baseline values.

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


## Original-client monster mapping

The original GetRaceByPM(race, Appr) mapping is implemented in MonsterActionResolver.kt using the pinned Actor.pas source. It resolves these Race groups to their MA table IDs:

- 9→MA9; 10→MA10; 11→MA11; 12/24→MA12.
- 13/14/17/18/23→MA14; 15/22→MA15; 16→MA16.
- 19/20/21/37/40/45/52/53/64–69/73/74/79→MA19.
- 30/31→MA17; 32→MA24; 33→MA25; 34/90→MA30; 35→MA31; 36→MA32.
- 41/42→MA20; 43→MA21; 47→MA22; 48/49→MA23.
- 54→MA28; 55→MA29; 60/61/62/70/71/72→MA33; 63→MA34.
- 75/77→MA39; 76→MA38; 78→MA40; 80→MA42; 81→MA43.
- 83→MA44; 84–89→MA45; 98→MA27; 99→MA26.
- Race 50 is selected by Appr: 23→MA36; 24/25/27/32→MA37; 26/28/29/30/31/33/34/51→MA35; 35–41/48–50/52/53→MA41; 42–47→MA46; otherwise the original source defaults to MA35.

The original frame formula is start + directionSlot × (frame + skip) + frameInAction. The resolver exposes this only for an already-resolved 0..7 direction slot. It does not convert the scheduler's 0..3 monster direction values; that mapping remains explicitly pending.

Zero-frame action records are preserved as source data and return no frame index. Unknown Race values return no action table instead of being assigned a guessed default.

Static cross-check against the pinned `Actor.pas` was run after import: all 36 referenced MA structures (MA9, MA10..MA12, MA14..MA46) match the seven action records field-for-field (`start/frame/skip/ftime/usetick`); all 68 explicit non-50 Race branches match the Kotlin Race→MA map; all 31 Race 50 Appr branches match the Kotlin appearance map. This is original-Delphi baseline verification, not a claim that the anniversary Android port implements these monster tables.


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


## Original monster asset selection by Appr

MonsterAssetResolver.kt follows the active `TActor.LoadSurface -> MShare.GetMonImg(m_wAppearance)` path in the pinned Delphi source, not the separate `aGetMonImg` helper:
- For Appr < 1000, library unit = Appr div 10; otherwise unit = Appr.
- Unit 80 selects `Data/Dragon.wil`; unit 90 selects `Data/Effect.wil`; all other in-range units below 1000 select `Data/Mon{unit+1}.wil`.
- Units >= 1000 select `Graphics/Monster/{unit}.wil`. The Android app scans this sibling directory separately, accepts only numeric FileIdx 1000..9999 with a matching WIX and a nonzero WIL index count, and enables one-shot preview only when that pair exists.
- The source library cache is `g_WMonImagesArr[0..9999]`; out-of-range units fall back to unit 0 before file-name selection.
- The exact GetOffset table for Appr units 0–27, 80 and 90 is embedded. For Appr >= 1000, GetOffset returns zero.
- The active actor path chooses the monster WIL library from Appr, not the DB RaceImg field. Race selects the MA action table; Appr selects the WIL library and base frame offset.

The separate `aGetMonImg` helper has a different switch and commented-out cases; it is not used by the active `TActor.LoadSurface` call inspected here. The entity status reports the resolved active GetMonImg WIL path, whether a Data pair is present, and the source-derived frame offset. The server direction domain remains 0..3; conversion to the original 0..7 direction slot is still not inferred.

## Original frame-clock boundary

The original Delphi client uses a strict greater-than time boundary, not a greater-than-or-equal boundary:
- `Actor.pas` actor frame progression checks `GetTickCount - m_dwStartTime > m_dwFrameTimetime`, advances one frame, then resets `m_dwStartTime := GetTickCount`.
- `AxeMon.pas` monster Run implementations use the same strict comparison and reset behavior.
- `magiceff.pas` `TNormalDrawEffect.Run` checks `GetTickCount - steptime > NextFrameTime`, advances one frame, then resets `steptime := GetTickCount`.

Android `OriginalFrameClock` follows that strict boundary. Hum and monster previews advance at most one frame per due callback and reset their action timestamp to the current monotonic tick. `MagicEntity` retains per-entity frame/tick state and also advances one frame per due call. Choreographer is only the redraw scheduler; it does not define the animation frame number.


## NPC race 50 is not part of the monster body preview path

The original Actor.pas separates TNpcActor.CalcActorFrame from the monster TActor path. TNpcActor applies `m_btDir := m_btDir mod 3` and obtains its body base through `GetNpcOffset`, not `GetOffset`. Race 50 also has appearance-specific NPC effects. Therefore race 50 is excluded from MonsterPreviewResolver and the monster one-shot UI; it must be implemented later as a distinct NPC renderer. The monster direction selector remains a diagnostic original 0..7 slot and is not a conversion from the server's 0..3 domain.
