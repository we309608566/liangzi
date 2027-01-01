# Mir2 action, asset and render evidence

## Source priority (locked)

1. **Highest priority — ten-anniversary client migration:** `we309608566/mir2`, branch `android-client-rebuild`, pinned commit `1e306daad5c380ed41c20e3cb40b6f80bf9091c`. Its Android migration implementation and real client Data/LFS assets take precedence. The parser source blob and the WIX/LFS pointer blobs referenced below were checked against this pin; the same blobs are also present at the later sample-export commit `01043bc8557d29cdc2fb4d520bdaf6c7e752e160`.
2. **Second priority — original client source:** `lzxsz/MIR2`, pinned commit `98711dad31567d9a7e272956f6c5a2487000848`. Use only where the migration repository does not implement the relevant behavior; it cannot override conflicting migration behavior.
3. **Lowest priority — later auxiliary repositories:** `we309608566/mir2-heroes` and `we309608566/mir2-applem2`. Cross-check only; never override either of the first two sources.

`we309608566/mir2-debug` commit `a74dd05f0030015932fe78caea9d68f1c4ac635a` is the separate Android168 C++/JNI/Kotlin architecture baseline. It is useful for porting architecture and cross-checking source code, but it does not replace the locked behavior-source priority above.

When sources disagree, the ten-anniversary migration repository wins, then the original client source. The two auxiliary repositories never override either.


## Actor-specific monster death overlay source mapping (rendering blend still blocked)

The second-priority original client `lzxsz/MIR2`, pinned commit `98711dad31567d9a7e272956f6c5a2487000848`, has two active actor-specific death effects that are not represented by the common MA action record:

- `PlayScn.pas:NewActor` creates `TExplosionSpider` for Race 36 and `TFlyingSpider` for Race 37.
- Race 36, `AxeMon.pas:TExplosionSpider.CalcActorFrame/LoadSurface`: on `SM_NOWDEATH`, it starts an actor-owned effect at the same action start/time/end as ActDie; `LoadSurface` selects `WMon14Img` frame `730 + effectFrame - effectStart`. Its inherited `TGasKuDeGi.DrawEff` draws the cached effect using the WIL frame's own `ax/ay` offsets. Android overlays therefore use WMon14's per-frame draw offsets and synchronize the effect's frame clock with ActDie.
- Race 37, `AxeMon.pas:TFlyingSpider.CalcActorFrame`: on `SM_NOWDEATH`, it creates `TNormalDrawEffect(m_nCurrX,m_nCurrY,WMon12Img,1420,20,m_dwFrameTime,True)`. This is a separate 20-frame effect clock, so the Android preview lets it continue after the body's ActDie frames finish. `magiceff.pas:TNormalDrawEffect.DrawEff` converts the map tile to screen coordinates, subtracts `UNITX/2` and `UNITY/2`, then adds the WIL frame's `px/py`; the preview carries the fixed tile-center offset (-24,-16) and the frame's own WIL offsets separately.
- `ClMain.dfm` binary component properties verify `WMon14Img → Data/Mon14.wil` and `WMon12Img → Data/Mon12.wil`. Both use local WIL/WIX pairs only after the complete requested frame range is preflighted.
- `MonsterDeathEffectAssetIndexTest` embeds the original primary-repository `Mon14.WIX` and `Mon12.WIX` index bytes and verifies that Mon14 indices 730–739 and Mon12 indices 1420–1439 are populated in the real 780-entry / 3,610-entry indexes. This validates index-slot availability only; pixel payload/header validation still uses the user's actual WIL files at runtime.
- These are the only two actor-specific death overlay source mappings found. Both active call paths use `DrawBlend(..., 1)` rather than the ordinary transparent `surface.Draw(..., TRUE)` path. The exact `DrawBlend` blend equation is not established by the available source, so the Android renderer now deliberately skips these overlays and displays a clear status warning instead of substituting ordinary GL alpha blending. Other legacy `LoadSurface` implementations in `AxeMon.pas` are commented out and are not ported.

- Additional source distinction checked at pinned `lzxsz/MIR2@98711dad31567d9a7e272956f6c5a2487000848`: `GameOfMir/Component/DelphiX/Source/newPixelsDX.pas:2101` defines a *method* `TGrafixSurface.DrawBlend(Image, Xpos, Ypos, Pattern, Opacity)` over a 16-bit `TPictureCollectionItem`; lines 2153–2154 derive 6-bit source/destination weights from `Opacity`, and lines 2188/2235 implement transparent-key skipping and RGB565 blending. Actor/AxeMon callsites instead invoke a four-argument global `DrawBlend(destinationSurface, x, y, sourceSurface, 1)`. `DXDraws.pas` does not declare the global helper, and the readable source search does not locate its implementation. Therefore the `TGrafixSurface` method is not signature-compatible evidence for the game call, and `Opacity=1` must not be used to infer the global helper's equation. Race 36/37 overlays remain disabled until that exact helper or an equivalent executable reference is found.

## Original-client monster direction protocol (migration-source gap)

Pinned second-priority original source: `lzxsz/MIR2`, commit `98711dad31567d9a7e272956f6c5a2487000848`. The highest-priority anniversary Android migration does not implement the ordinary monster direction message path, so this source is used only to establish the client-side handling:

- `PlayScn.pas:TPlayScene.NewActor` passes the low byte of `cdir` into the actor constructor (source lines 2411 and 2442).
- `Actor.pas` assigns `m_btDir := msg.dir` for ordinary `TActor` messages (source lines 1564 and 1581).
- `Actor.pas:TActor.CalcActorFrame` uses `m_btDir × (frame + skip)` directly in the action-frame stride (source lines 1378, 1387, 1412, 1422 and 1430).
- The separate `TNpcActor.CalcActorFrame` path applies `m_btDir mod 3`; Race 50 is excluded from this ordinary-monster preview.

This proves that the original ordinary actor client does not convert or clamp the received direction value before using it as a sprite direction slot. It does **not** prove that the real server always sends only 0..3. The local simulated server deliberately retains the user-locked 0..3 input contract and passes each value unchanged to the client; it does not invent a 0..3→0..7 conversion or claim a compass order for the four local values. The original source's broader direction enum is not used to silently expand the local simulator's contract.

## Hum action table (mixed source tiers; not a unified primary-source confirmation)

The Stand/Walk/Run timing and frame selection in `MirActionResolver.kt` come from the highest-priority `we309608566/mir2` Android port: `MirMapRenderer.kt` and `VirtualJoystick.kt`. The original HA table's Walk (90 ms) and Run (120 ms, start 128) values are retained here only as source comparison; the active Android port overrides them with Walk (120 ms, start 64) and Run (72 ms, start 64). The remaining exposed Hum actions come from the second-priority original `lzxsz/MIR2` `Actor.pas:HA` table at commit `98711dad31567d9a7e272956f6c5a2487000848`; the auxiliary table is no longer used for Hum actions. The action frame index is relative to one 600-frame dress set:

`start + direction × (frame + skip) + frameInAction`

| Action | start | frame | skip | ftime ms | useTick |
|---|---:|---:|---:|---:|---:|
| Stand | 0 | 4 | 4 | 200 | — |
| Walk | 64 | 6 | 2 | 120 | — |
| Run | 64 | 6 | 2 | 72 | — |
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

`GetWHumImg` adds the per-library dress offset when resolving the WIL index. Although the HA table lists `ActStruck.ftime=70`, the active `SM_STRUCK` branch overrides it with `max(80, 200 - Level × 5)`; the preview now requires an explicit character level and does not use 70 ms as a runtime default. `SM_SPELL` normally uses HA ftime 60 ms, but EffectNumber 26 halves that interval; without a verified active spell EffectNumber the preview retains the base 60 ms and does not infer the override. `ActFireHitReady` is declared in the original HA record, but the `SM_READYFIREHIT` execution branch is commented out in `Actor.pas`, so it is not exposed as a playable action.

## Hum body and hair libraries (primary port and original feature mapping)

The highest-priority Android port `we309608566/mir2`, branch `android-client-rebuild`, `MirMapRenderer.kt`, uses the concrete default body and hair indices `1200 + frame`. This is consistent with the second-priority original client mapping for dress 2 and hair style 1, sex 0.

Original `ClMain.pas:GetWHumImg(Dress, sex, nFrame)` uses:
- `FileIdx = (Dress - sex) div 2`.
- If `FileIdx < 50`, the shared `g_WHumImgImages` resource is `Data/Hum.wil`, with frame index `600 * Dress + nFrame`.
- If `FileIdx >= 50`, the dynamic path is `Graphics/Human/{FileIdx}.wil`, with frame index `600 * sex + nFrame`.
- Current Data/Hum sample has 14,400 entries = 24 complete dress sets; the preview exposes those verified Data slots. The app also scans the original `Graphics/Human/{FileIdx}.wil/.wix` directory and exposes dynamic dress features only when the exact pair exists and all 600 slots for the selected sex are populated.

Original `Actor.pas` hair selection computes `m_btHair = HAIRfeature(feature)`, clamps against `Hair.ImageCount / 600 / 2`, multiplies the style by 2, and uses `600 * (hairStyle * 2 + sex) + CurrentFrame`. Hair.WIL has 3,600 entries = three styles × two sexes × 600 frames. Style 0 is no hair; styles 1 and 2 use the sex-specific 600-frame blocks. The primary Android port's `hairIndex=1200+frame` is exactly style 1, sex 0 under this mapping.

## Weapon library dispatch and draw order (original client source)

The second-priority original `lzxsz/MIR2` source `ClMain.pas:TfrmMain.GetWWeaponImg(Weapon, sex, nFrame)`, pinned commit `98711dad31567d9a7e272956f6c5a2487000848`, defines the active mapping:
- `FileIdx = (Weapon - sex) div 2` (Delphi integer division).
- If `FileIdx < 100`, use the single `g_WWeaponImages` component, whose file is `Data/Weapon.wil`; frame index is `600 * Weapon + nFrame`.
- If `FileIdx >= 100`, use the dynamic `Graphics/Weapon/{FileIdx}.wil` file; frame index is `600 * sex + nFrame`.
- The dynamic path is only enabled when an actual matching WIL/WIX pair exists under the original relative directory. No file is fabricated.

The inspected Data sample has:
- `Weapon.wil/.wix`: 45,600 entries = 76 complete 600-frame feature sets, so this pair exposes only feature values 0..75.
- `Weapon2.wil/.wix` and `Weapon3.wil/.wix` exist as independently browsable Data files, but they are not selected by this original `GetWWeaponImg` implementation. The auxiliary repository's Weapon2/Weapon3 feature ranges are not used for the original playback path.

`WeaponLayerOrder.kt` contains the original `WORDER[sex, humFrame]` table from `Actor.pas`. All 1,200 values (two rows × 600 frames) were compared against the original source and match exactly:
- 0: draw weapon before the body.
- 1: draw weapon after the body and hair.
Sex affects the WORDER row and the dynamic weapon file/index branch.

## Monster action and asset resolution

`MonsterActionResolver.kt` uses the original `lzxsz/MIR2` `Actor.pas:GetRaceByPM` dispatch at pinned commit `98711dad31567d9a7e272956f6c5a2487000848`:
- The original source defines 38 MA tables. The 38 Kotlin table definitions were parsed and compared field-by-field against the second-priority original `Actor.pas` records for ActStand, ActWalk, ActAttack, ActCritical, ActStruck, ActDie and ActDeath: all 266 action records match exactly, including MA19's zero-frame ActCritical. The auxiliary `mir2-applem2` copy remains cross-check evidence only and is not the runtime source.
- The original GetRaceByPM dispatch uses 36 unique MA table IDs. Only its direct Race mappings and its Race 50 Appr-specific branch are enabled; extra auxiliary-only Race/Appr overrides are disabled.
- Race 50 follows the NPC action path and is excluded from the monster body preview.
- `ActCritical` remains in the raw MA table records, but no runtime selection branch for it was found in the original `Actor.pas`; the preview therefore keeps its metadata but excludes it from playable actions.
- Zero-frame actions remain source data but cannot produce a frame index.
- Normal action frame addressing is `start + directionSlot × (frame + skip) + frameInAction`. `SM_NOWDEATH` plays the full `ActDie` sequence; `SM_DEATH` sets start=end to the final `ActDie` frame and is exposed separately as the one-frame `DIE_FINAL` preview. The `SM_SKELETON` / `ActDeath` branch is different again: `start + directionSlot + frameInAction`; the implementation and regression tests preserve both special cases.
- Reachable MA9/MA10/MA11/MA12 rows include `ActDeath.frame=1, ftime=0`. These are exposed as immediate one-frame skeleton poses: the renderer draws the exact frame once and stops without inventing a nonzero timing interval. The async decode is allowed to finish after the action clock stops, so the pose remains visible.

Original `MShare.pas:GetMonImg(Appr)` selects a cached WIL component using `nUnit = Appr div 10` for Appr<1000, or `nUnit = Appr` for Appr>=1000. Values outside `g_WMonImagesArr[0..9999]` are reset to unit 0. File templates are defined in `Share.pas`:
- Standard units: `Data/Mon{nUnit+1}.wil` (`MONIMAGEFILE = 'Data\\Mon%d.wil'`)
- Unit 80: `Data/Dragon.wil`
- Unit 90: `Data/Effect.wil`
- Units >=1000: `Graphics/Monster/{nUnit}.wil` (`MONIMAGEFILEEX = 'Graphics\\Monster\\%d.wil'`)

The original `ClMain.dfm` binary component stream (Git blob `524e85c96a8c21e61d592b3df3da25f206aac472` at pinned source commit `98711dad31567d9a7e272956f6c5a2487000848`) was decoded and its `FileName` properties inspected directly: WMonImg through WMon18Img bind to `Data/Mon1.wil` through `Data/Mon18.wil`, and WEffectImg binds to `Data/Effect.wil`. In particular, the fixed-effect components WMon12Img and WMon14Img are now proven to bind to `Data/Mon12.wil` and `Data/Mon14.wil`. Runtime rendering still requires a real matching WIL/WIX pair; a missing pair is reported as unavailable. The highest-priority anniversary Android-port repository also contains these exact WIL/WIX pairs at later sample-export commit `01043bc8557d29cdc2fb4d520bdaf6c7e752e160` (the WIL/WIX Git blobs are identical at the primary pin): Mon12.wil is a 26,538,688-byte LFS object with SHA-256 `14451b341cd6f2c39d8b1b4d4e420f8f14f6b1d36457bd5b9ca60309de3af2c8`, paired with a 3,610-entry `#INDX` WIX; Mon14.wil is a 12,226,640-byte LFS object with SHA-256 `18c277042a2d84cd4b002ebe67b1434565e68cbabd5998490153e2bc7d3aaeb2`, paired with a 780-entry `#INDX` WIX. The WIX entry counts cover the referenced fixed-effect ranges (Mon12 1420–1439; Mon14 410–415 for ClMain type 0/1 and 730–739 for Race 36 MA32 ActDie). The ten-frame 730-based actor effect length comes from the original MA32 ActDie record; each actual WIL record boundary is validated before decoding. `Actor.GetOffset(Appr)` is ported for its explicit 0..27, 80 and 90 branches; Appr>=1000 exits with zero. There is no negative-Appr early exit in the original function: e.g. Appr=-1 uses Delphi div/mod semantics and returns -280; the asset resolver preserves this rather than clamping the offset. Unlisted special-case positions return zero. Race selects the MA action table; Appr selects the library and base frame offset. DB `RaceImg` is retained as raw data and is not substituted for Appr.

Pinned original source `lzxsz/MIR2` commit `98711dad31567d9a7e272956f6c5a2487000848`: `PlayScn.pas` lines 2411/2442 pass `Lobyte(cdir)` to `NewActor`; `Actor.pas` lines 1564/1581 assign `m_btDir := msg.dir`; `Actor.pas:TActor.CalcActorFrame` lines 1378/1387/1412/1422/1430 use `m_btDir × (frame + skip)` directly. No client-side 0..7 remapping exists for ordinary monsters. `TNpcActor.CalcActorFrame` line 2900 alone applies `m_btDir mod 3`; Race 50 is excluded from this monster path. The local simulated server keeps its user-defined 0..3 input domain and those values are passed unchanged as sprite slots 0..3; the original client source does not establish that every real server message is limited to 0..3.

## Magic effect resolution

`MagicEffectResolver.kt` now ports the active `GetEffectBase(mag,mtype)` implementation from the second-priority original `lzxsz/MIR2` source, `GameOfMir/MirClient/magiceff.pas`, pinned commit `98711dad31567d9a7e272956f6c5a2487000848`:
- Active `mtype=0`: only `8,27,33..35,37..39,41..48` select `g_WMagic2Images`; all other values select `g_WMagicImages`. The active `EffectBase[0..30]` table supplies the base index only for values in that range; values outside it retain index 0.
- Active `mtype=1`: values 0..4 use `HitEffectBase[0..4]` from `g_WMagicImages`; values >=5 select `g_WMagic2Images` with base index 0.
- `mtype=2` has no branch in this source's `GetEffectBase`; it returns unresolved/null.
- The extended 1.80 table and the Dragon/Monster-specific branches visible in the source are commented out and are not enabled.

The resolver returns only the library and base frame. It does not infer frame count, timing, movement, collision, target tracking or layer. The separate fixed-position Magic2 sample preview is based on real local frame ranges 670–679 and 690–699; it is not presented as a complete Magic skill mapping.

## Frame-clock behavior

The highest-priority 10th-anniversary Android port `we309608566/mir2` at pinned commit `1e306daad5c380ed41c20e3cb40b6f80bf9091c` defines the currently implemented Hum scene animation:
- `MirMapRenderer.kt`: idle frame `direction*8+frame`; walk and run both use `64+direction*8+frame`, six frames per direction.
- `VirtualJoystick.kt`: animation frame interval 120 ms walking and 72 ms running; movement step interval is separately 240 ms walking / 125 ms running. `MirMapRenderer.kt` advances by elapsed/frameDuration and idle uses 200 ms.
- `PortFrameClock` follows elapsed-time catch-up; display refresh and Swappy do not determine animation frame numbers. Frame decoding runs on a single worker with one active decode and a one-entry pending queue; newer frame requests discard the oldest queued request so slow storage cannot accumulate an unbounded backlog of stale animation frames.

For actions absent from the primary Android port, the second-priority original client uses its `Actor.pas` HA table and per-actor `GetTickCount` timing:
- `SM_STRUCK` overrides HA `ftime` with `max(80, 200 - Level*5)`; the UI requires an explicit character level.
- `SM_SPELL` normally uses HA ftime 60 ms, but EffectNumber 26 halves it. Without a verified EffectNumber command, the preview retains the base interval.
- Fixed Magic effects use strict `GetTickCount delta > ftime`, advance one frame and reset the timestamp in `magiceff.pas:TNormalDrawEffect.Run`.

Fixed Magic callsites are from original `ClMain.pas:6696-6710` (types 0 and 1 use WMon14Img / `Data/Mon14.wil` frame 410, 6 frames, 120 ms; types 2 and 3 use Magic2 frames 670/690, 10 frames, 150 ms) and `AxeMon.pas:1824-1828` (WMon12Img / `Data/Mon12.wil` frame 1420, 20 frames, actor-provided interval, `boC8=True` → `DrawBlend(...,1)`). Both WMon12 and WMon14 bindings are proven by the DFM component FileName values. The ordinary ClMain fixed effects use `boC8=False`, so they use the normal transparent draw path. `GameOfMir/MirClient/magiceff.pas:TNormalDrawEffect.DrawEff` lines 1449–1463 converts `FlyX/FlyY` through `ScreenXYfromMCXY`, then uses the same position equation in both branches: normal `surface.Draw` and blended `DrawBlend` both use `nRx+nPx-UNITX div 2, nRy+nPy-UNITY div 2`. `Grobal2.pas` lines 45–46 define `UNITX=48`, `UNITY=32`; therefore ClMain fixed effects types 0–3 and Race 37 `TFlyingSpider` use `drawOffsetX=-24`, `drawOffsetY=-16`. Race 36 `TExplosionSpider` is a different path: `AxeMon.pas:TGasKuDeGi.DrawEff` lines 1151–1165 draws `AttackEffectSurface` at `dx+ax+m_nShiftX, dy+ay+m_nShiftY`; `TExplosionSpider.LoadSurface` obtains `ax/ay` from the effect frame header, so no extra tile-center subtraction is applied. Both monster overlays call `DrawBlend(...,1)`, but its pixel blend equation is still not verified; the app therefore continues to disable Race 36/37 overlays rather than substituting ordinary GL blending. Choreographer and Swappy schedule display opportunities only.

## WIL/WIX and compressed variant boundary

The standard preview reader supports observed `#ILIB/#INDX` WIL/WIX pairs, prefers embedded RGBQUAD palettes, and falls back only to same-stem `.PAL` files of exactly 768-byte RGB or 1,024-byte RGBQUAD. It supports indexed 8-bit pixels and validated little-endian RGB565 16-bit input. It selects packed or DWORD-aligned row stride per frame from the physical record boundary, because the primary Android port uses DWORD-aligned rows while inspected real LFS samples from that same highest-priority repository include tightly packed 8-bit records.

The auxiliary `wmM2Zip.pas` reference describes a separate compressed `WIL/WZX` variant: a 16-byte `TWZImageInfo` header, `nSize` compressed payload and zlib decompression. The inspected Data inventory contains WIL/WIX pairs and no WZX index files; WIL/WZX compressed support is not claimed by the current standard WIL/WIX reader. A matching WIL/WZX sample is required before implementing and validating that separate path.

## Client/server simulation boundary

GameScheduler sends business commands only: SELECT_ENTITY(row), PLAY_ACTION(action), PLAY_MONSTER_ACTION(action), SET_MONSTER_DIRECTION(0..3), and SPAWN_FIXED_MAGIC_EFFECT(type, mapX, mapY). It never sends WIL indices, frame numbers, frame timing, direction stride or decoded bitmaps. The client resolves all local action and asset data.


## Monster skeleton/death frame addressing correction

The original `Actor.pas:SetCurrentAction` branch for `SM_SKELETON` sets `m_nStartFrame = ActDeath.start + m_btDir` and then adds the in-action frame. It does **not** use the normal `direction × (frame + skip)` stride used by `SM_TURN`, `SM_WALK`, `SM_HIT`, `SM_STRUCK` and `SM_NOWDEATH`. `MonsterActionResolver.frameIndex` now keeps this separate formula for `MonsterAction.DEATH`; a regression test checks MA14 direction 3 starts at 343 (not 370). Zero-ftime ActDeath rows remain unavailable to timed playback rather than assigning a guessed interval.


## External PAL fallback integration coverage

The unit test `WilLibraryPaletteFallbackTest` builds minimal real-format `#ILIB/#INDX` pairs with no embedded palette and verifies sibling `.pal` fallback for both accepted encodings: 768-byte RGB and 1024-byte RGBQUAD. It also verifies that a 769-byte sibling PAL is rejected. Index zero remains transparent. This is synthetic integration coverage of the actual `WilLibrary` constructor path; it does not claim that a real client `.pal` file was found in the current phone Data directory.

## Spider death-effect WIX index checks (index-only, not pixel decode)

The two original WIX files are present in the highest-priority anniversary Android-port repository at pinned commit `1e306daad5c380ed41c20e3cb40b6f80bf9091c`; their Git blob SHAs match the later sample-export commit `01043bc8557d29cdc2fb4d520bdaf6c7e752e160` exactly. The pinned binary index data was copied into test resources and checked with the app's WIX reader:

- `Data/Mon14.WIX`: 780 entries; indices 730..739 are all non-empty. These are the ten frames selected by Race 36 / MA table 32 ActDie (10 frames, 80 ms).
- `Data/Mon12.WIX`: 3,610 entries; indices 1420..1439 are all non-empty. These are the twenty fixed-effect frames selected by Race 37.
- The primary repository's LFS sample artifact does not include the Mon12/Mon14 WIL payloads. The tests therefore validate the real WIX offset tables only, using a sparse WIL length stub; they do not claim pixel payload/decompression validation. On-device playback still requires the real matching WIL/WIX pair and validates every requested WIL frame record before enabling the overlay.


### Real WIL slot coverage for the exposed Hum actions

The actual anniversary Data artifact was checked against every action range above, not just the WIX header counts. In `Hum.wil/.WIX`, all 24 dress blocks × 600 frames are populated; for the primary-port default dress 2, every exposed action frame across all eight direction slots is a non-empty WIX record with valid dimensions and a payload contained by the next physical record boundary (Stand 32, Walk 48, Run 48, RushLeft 24, RushRight 24, WarMode 8, Hit 48, HeavyHit 48, BigHit 64, Spell 48, Sitdown 16, Struck 24, Die 32). In `Hair.wil/.WIX`, all six style/sex blocks × 600 frames are populated, including all 416 distinct frame slots referenced by these action ranges for style 1/sex 0. In `Weapon.wil/.wix`, all 45,600 slots are populated as 76 complete 600-frame feature blocks. This confirms data-slot availability for the tested mappings; it does not independently prove that every original HA row is reachable in the anniversary port's live gameplay protocol.
## Active Magic2 extended-ID dispatch

`GameOfMir/MirClient/magiceff.pas:GetEffectBase` (pinned `lzxsz/MIR2` commit `98711dad31567d9a7e272956f6c5a2487000848`, lines 336–398) explicitly selects `g_WMagic2Images` for mtype 0 IDs 8, 27, 33–35, 37–39 and 41–48. The active `EffectBase` array is only `[0..30]`; the 1.80 extended table for IDs 32–49 is commented out. Since `idx` is initialized to zero, IDs 33–48 in those explicit Magic2 branches retain frame base 0. The resolver preserves this active behavior without enabling the commented extended offsets. Other unresolved IDs remain rejected by the preview resolver rather than being fabricated.
