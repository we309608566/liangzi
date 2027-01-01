# Mir2 action, asset and render evidence

## Source priority (corrected)

1. **Highest priority:** `we309608566/mir2-debug`, pinned Android168 baseline commit `a74dd05f0030015932fe78caea9d68f1c4ac635a` (branch `scene-engine-foundation` later advanced to `3bc72fb4748de1f4c8f25d2bf87f9bb2fa3cbf6c`). Its Android port code and actual client Data/LFS samples take precedence.
2. **Second priority:** `lzxsz/MIR2` — the original client repository/source reference.
3. **Last priority / auxiliary only:** `we309608566/mir2-heroes` and `we309608566/mir2-applem2`, plus additional cross-checks such as `pyq0109/mirgo`, `zrzppp/mir2-heroes`, `etorth/mir2x`, and `DwBeta/MirClient`. These may locate hypotheses or cross-check details but cannot override the first two repositories.

**Source-tier correction:** Hum Stand/Walk/Run and the native WIL decoder baseline are grounded in the highest-priority `we309608566/mir2-debug` Android168 source. Monster Race→MA dispatch, `MShare.GetMonImg`, `Share` filename templates and `Actor.GetOffset` are grounded in the second-priority original `lzxsz/MIR2` source. The MA action table records were cross-compared with the auxiliary copy; this comparison does not elevate the auxiliary repository. Magic effect mapping still comes from the auxiliary `mir2-applem2` reference and remains provisional until verified against the highest-priority source.

When sources disagree, the first-priority migration repository wins, then the original repository. Auxiliary source material never overrides either. Real binary samples validate only the specific file layout and availability they actually demonstrate.

## Hum action table (mixed source tiers; not a unified primary-source confirmation)

The Stand/Walk/Run timing and frame selection in `MirActionResolver.kt` come from the highest-priority Android168 client port `we309608566/mir2-debug` at commit `a74dd05f`. The remaining exposed Hum actions come from the second-priority original `lzxsz/MIR2` `Actor.pas:HA` table at commit `98711dad31567d9a7e272956f6c5a2487000848`; the auxiliary table is no longer used for Hum actions. The action frame index is relative to one 600-frame dress set:

`start + direction × (frame + skip) + frameInAction`

| Action | start | frame | skip | ftime ms | useTick |
|---|---:|---:|---:|---:|---:|
| Stand | 0 | 4 | 4 | 200 | 0 |
| Walk | 64 | 6 | 2 | 90 | 2 |
| Run | 128 | 6 | 2 | 120 | 3 |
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

## Hum body and hair libraries (original source mapping, pending priority-port binary confirmation)

The `MShare.GetWHumImg` component-selection rule below is from the auxiliary `mir2-applem2` source and remains provisional until checked against the first-priority migration repository. The observed `Hum.WIX` count is from the second-priority original repository's real sample:
- Dress 0..23: `g_WHums[0]`, image-set index = Dress.
- Dress 24..47: `g_WHums[1]`, image-set index = Dress - 24.
- Dress 48..199: `g_WHums[2]`, image-set index = Dress - 48.
- Dress 200 and above: `g_WHums[3]`, image-set index = Dress - 200.
- Each set uses `HUMANFRAME = 600`; the actual frame index is `600 × imageSetIndex + currentHumFrame`.

The inspected Data sample has `Hum.WIX = 14,400` entries, exactly 24 complete 600-frame sets. The current UI therefore exposes only Dress 0..23 from the verified Hum pair; the other `g_WHums` component filenames are not guessed.

Primary `Actor.pas` defines `HUMHAIRANFRAME = 920` and sets `m_nHairOffset = 920 × m_btHair`. In the normal non-horse, non-Cbo actor path, the hair image index is `m_nHairOffset + CurrentFrame`; sex is not part of this formula. Hair feature 0 is treated as no hair by the preview. The real Hair.WIX contains 3,600 entries, so the source stride yields three style slots (0, 1, 2). The preview computes `920 × hairStyle + currentHumFrame`. Horse and Cbo hair paths use separate source branches and are not included in this preview.

## Weapon libraries and draw order (auxiliary component mapping)

The `MShare.GetWWeaponImg(Weapon, sex, nFrame)` component-selection and `WORDER` rules below are from the auxiliary `mir2-applem2` source and remain provisional until checked against the first-priority migration repository. The observed file counts are from the second-priority original repository's real samples. does not use its sex parameter to choose a WIL index. It selects the component and local image-set index as follows:

| Weapon feature | Source component | Image-set index |
|---:|---|---:|
| 0..75 | `g_WWeapons[0]` | Weapon |
| 76..117 | `g_WWeapons[1]` | Weapon - 76 |
| 118..199 | `g_WWeapons[2]` | Weapon - 118 |
| 200..255 | `g_WWeapons[3]` | Weapon - 200 |

The WIL frame is `600 × imageSetIndex + currentHumFrame`. The inspected Data inventory contains:
- Weapon: 45,600 entries = 76 complete sets.
- Weapon2: 16,800 entries = 28 complete sets.
- Weapon3: 6,000 entries = 10 complete sets.

The preview exposes only feature slots whose complete 600-frame sets exist in the matching observed Data pair: Weapon 0..75, Weapon2 76..103, and Weapon3 118..127. Source ranges beyond those present frame counts remain unavailable. The filename binding for `g_WWeapons[3]` is unresolved; no `Graphics/Weapon` path is invented.

`WeaponLayerOrder.kt` contains the exact primary `WORDER[sex, humFrame]` table: two rows of 600 values, all 0 or 1. Both rows were compared against the primary source and all 1,200 values match.
- 0: draw weapon before the body.
- 1: draw weapon after the body and hair.
- Sex affects this draw-order table; it does not affect `GetWWeaponImg` frame indexing.

## Monster action and asset resolution

`MonsterActionResolver.kt` uses the original `lzxsz/MIR2` `Actor.pas:GetRaceByPM` dispatch at pinned commit `98711dad31567d9a7e272956f6c5a2487000848`:
- The original source defines 38 MA tables; all 38 shared table definitions in the auxiliary `mir2-applem2` copy were compared field-by-field for ActStand, ActWalk, ActAttack, ActCritical, ActStruck, ActDie and ActDeath and matched exactly.
- The original GetRaceByPM dispatch uses 36 unique MA table IDs. Only its direct Race mappings and its Race 50 Appr-specific branch are enabled; extra auxiliary-only Race/Appr overrides are disabled.
- Race 50 follows the NPC action path and is excluded from the monster body preview.
- Zero-frame actions remain source data but cannot produce a frame index.
- Direction slot frame indexing is `start + directionSlot × (frame + skip) + frameInAction`.

Original `MShare.pas:GetMonImg(Appr)` selects a cached WIL component using `nUnit = Appr div 10` for Appr<1000, or `nUnit = Appr` for Appr>=1000. Values outside `g_WMonImagesArr[0..9999]` are reset to unit 0. File templates are defined in `Share.pas`:
- Standard units: `Data/Mon{nUnit+1}.wil` (`MONIMAGEFILE = 'Data\\Mon%d.wil'`)
- Unit 80: `Data/Dragon.wil`
- Unit 90: `Data/Effect.wil`
- Units >=1000: `Graphics/Monster/{nUnit}.wil` (`MONIMAGEFILEEX = 'Graphics\\Monster\\%d.wil'`)

These are executable original source branches, not filename guesses from the local Data inventory. The decoder still requires a real matching WIL/WIX pair before rendering; a missing file is reported as unavailable. `Actor.GetOffset(Appr)` is ported for its explicit 0..27, 80 and 90 branches; Appr>=1000 exits with zero. Unlisted special-case positions return zero. Race selects the MA action table; Appr selects the library and base frame offset. DB `RaceImg` is retained as raw data and is not substituted for Appr.

The client actor direction domain is 0..7. The simulated server command retains its independent 0..3 domain; no mapping from 0..3 to 0..7 is inferred. Race 50 is an NPC path and is not routed through the monster body preview.

## Magic effect resolution

`MagicEffectResolver.kt` now ports the active `GetEffectBase(mag,mtype)` implementation from the second-priority original `lzxsz/MIR2` source, `GameOfMir/MirClient/magiceff.pas`, pinned commit `98711dad31567d9a7e272956f6c5a2487000848`:
- Active `mtype=0`: only `8,27,33..35,37..39,41..48` select `g_WMagic2Images`; all other values select `g_WMagicImages`. The active `EffectBase[0..30]` table supplies the base index only for values in that range; values outside it retain index 0.
- Active `mtype=1`: values 0..4 use `HitEffectBase[0..4]` from `g_WMagicImages`; values >=5 select `g_WMagic2Images` with base index 0.
- `mtype=2` has no branch in this source's `GetEffectBase`; it returns unresolved/null.
- The extended 1.80 table and the Dragon/Monster-specific branches visible in the source are commented out and are not enabled.

The resolver returns only the library and base frame. It does not infer frame count, timing, movement, collision, target tracking or layer. The separate fixed-position Magic2 sample preview is based on real local frame ranges 670–679 and 690–699; it is not presented as a complete Magic skill mapping.

## Frame-clock behavior

The highest-priority Android168 source `we309608566/mir2-debug` at commit `a74dd05f` uses elapsed-time accumulation in `NativeEngine.cpp`:
- `drawActor()` selects idle `direction*8+frame`, walk `64+direction*8+frame`, and run `128+direction*8+frame`.
- `beginStep()` sets walk frame interval 90 ms and run interval 120 ms; `updateActor()` advances by elapsed intervals and carries the step timestamp forward. Idle advances every 200 ms.
- `PortFrameClock` implements elapsed-time catch-up for those three actions. Swappy and Choreographer do not determine animation frame numbers.

For actions absent from the Android port, the second-priority original client uses strict `GetTickCount delta > ftime`, advances one frame, then resets the timestamp:
- Additional Hum actions and monster actions: `Actor.pas` / `AxeMon.pas`.
- Fixed Magic effects: `magiceff.pas:TNormalDrawEffect.Run`.

`OriginalFrameClock` implements that fallback boundary. Fixed Magic callsites are from original `ClMain.pas:6696-6710` (types 0 and 1 use WMon14Img frame 410, 6 frames, 120 ms; types 2 and 3 use Magic2 frames 670/690, 10 frames, 150 ms) and `AxeMon.pas:1824-1828` (WMon12Img frame 1420, 20 frames, actor-provided interval, blend enabled). WMon12/WMon14 file bindings remain unresolved, so those two effects stay disabled until the component's actual WIL filename is proven. Choreographer and Swappy schedule display opportunities only.

## WIL/WIX and compressed variant boundary

The standard preview reader supports observed `#ILIB/#INDX` WIL/WIX pairs, prefers embedded RGBQUAD palettes, and falls back only to same-stem `.PAL` files of exactly 768-byte RGB or 1,024-byte RGBQUAD. It supports indexed 8-bit pixels and validated little-endian RGB565 16-bit input. It selects packed or DWORD-aligned row stride per frame from the physical record boundary, because the primary source uses DWORD-aligned rows while the inspected second-priority LFS samples include tightly packed 8-bit records.

The auxiliary `wmM2Zip.pas` reference describes a separate compressed `WIL/WZX` variant: a 16-byte `TWZImageInfo` header, `nSize` compressed payload and zlib decompression. The inspected Data inventory contains WIL/WIX pairs and no WZX index files; WIL/WZX compressed support is not claimed by the current standard WIL/WIX reader. A matching WIL/WZX sample is required before implementing and validating that separate path.

## Client/server simulation boundary

GameScheduler sends business commands only: SELECT_ENTITY(row), PLAY_ACTION(action), PLAY_MONSTER_ACTION(action), SET_MONSTER_DIRECTION(0..3), and SPAWN_FIXED_MAGIC_EFFECT(type, mapX, mapY). It never sends WIL indices, frame numbers, frame timing, direction stride or decoded bitmaps. The client resolves all local action and asset data.
