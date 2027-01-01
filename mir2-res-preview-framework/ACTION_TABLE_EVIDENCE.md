# Mir2 action, asset and render evidence

## Source priority (corrected)

1. **Highest priority:** the user's 10th-anniversary Android client migration/port repository. Its exact repository URL/full name has not yet been recovered in this workspace. No other repository may be promoted to this tier by assumption. Once identified, its source and binary samples take precedence.
2. **Second priority:** original client repository `we309608566/mir2`. Its Android port source and real LFS sample assets are used as the original-repository reference; they do not override the missing higher-priority migration source.
3. **Last priority / auxiliary only:** `we309608566/mir2-applem2`, `we309608566/mir2-heroes`, `pyq0109/mirgo`, and `lzxsz/MIR2`. These may be used to locate hypotheses or cross-check details, but their implementation is not confirmed original behavior and must not overwrite higher-priority evidence.

**Important correction:** the MA/HA tables, `GetMonImg`, `GetOffset`, `WORDER`, and `GetEffectBase` excerpts currently recorded below were extracted from `we309608566/mir2-applem2` (auxiliary tier), not from the required 10th-anniversary migration repository. Treat them as provisional reference data only. Runtime use must remain visibly marked as secondary/unverified until cross-checked against priority 1 or the original repository. The `we309608566/mir2` Data inventory and LFS binary samples remain valid evidence for file presence and binary format only.

When sources disagree, the first-priority migration repository wins, then the original repository. Auxiliary source material never overrides either. Real binary samples validate only the specific file layout and availability they actually demonstrate.

## Hum action table (mixed source tiers; not a unified primary-source confirmation)

The Stand/Walk/Run timing and frame selection in `MirActionResolver.kt` come from the Android implementation in the second-priority original repository `we309608566/mir2`. Other Hum actions remain auxiliary fallbacks from `mir2-applem2`; their exact values are not verified against the missing first-priority 10th-anniversary migration repository. The action frame index is relative to one 600-frame dress set:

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

`GetWHumImg` adds the per-library dress offset when resolving the WIL index. `ActFireHitReady` is declared but the corresponding `SM_READYFIREHIT` execution branch is commented out, so it is not exposed as a playable action.

## Hum body and hair libraries (auxiliary component mapping)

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

`MonsterActionResolver.kt` is generated from the primary `Actor.pas`:
- 110 unique MA tables are retained, with seven common action records (Stand, Walk, Attack, Critical, Struck, Die, Death).
- `GetRaceByPM(race, Appr)` dispatch is copied, including appearance-specific overrides for Race 10, 19, 23, 45, 47, 50, 85 and 86.
- Race 50 follows the NPC action path and is excluded from the monster body preview.
- Zero-frame actions remain source data but cannot produce a frame index.
- Direction slot frame indexing is `start + directionSlot × (frame + skip) + frameInAction`.

Primary `MShare.GetMonImg(Appr)` selects a component with `nUnit = Appr div 10 + 1`:
- nUnit 111..151: `g_WRideImages`.
- nUnit 81: Appr final digit 0..2 selects `g_WDragonImages`; digit 8 selects `g_WNpcs[1]`; other digits select `g_WNpcs[0]`.
- nUnit 82: `g_WKuLouImages`.
- nUnit 91: final digit 0..3 selects `g_WEffectImages`; other digits select `g_WMons[34]`.
- Other in-range units select `g_WMons[nUnit]`; out-of-range values retain the source default `g_WMons[1]`.

Only filename stems supported by observed Data inventory are used for direct pair matching. NPC, Ride, KuLou and higher-numbered WMon component bindings remain symbolic until their file bindings are proven.

Primary `Actor.GetOffset(Appr)` is ported across its explicit branches, including the later 32..56, 80, 81, 90, 100 and 110..150 ranges. Unlisted positions in special cases return zero; the function-level default is `(Appr mod 10) × 360`. Race selects the MA action table; Appr selects the monster image component and base offset. DB `RaceImg` is retained as raw data and is not substituted for Appr.

The client actor direction domain is 0..7. The simulated server command retains its independent 0..3 domain; no mapping from 0..3 to 0..7 is inferred. Race 50 is an NPC path and is not routed through the monster body preview.

## Magic effect resolution (auxiliary logic pending primary verification)

`MagicEffectResolver.kt` currently follows the auxiliary `mir2-applem2` `magiceff.pas:GetEffectBase` reference. These rules are provisional until checked against the first-priority migration repository:
- The complete `EffectBase[0..58]` and `HitEffectBase[0..8]` arrays match the primary source.
- mtype 0 covers Magic, Magic2, Magic6, Magic7, Magic10, Magic99, CboEffect, Dragon and selected `g_WMons` components.
- mtype 1 retains the source hit-library branches and conditional Magic7 availability.
- mtype 2 resolves the CboEffect branches; mag 8 selects Magic6 frame 510.
- `MAGICEX_AMYOUNSUL=101` and `MAGICEX_AMYOUNSULGROUP=102`; the GetEffectBase cases correspond to mag 100 and 101, both Magic99 frame 588.
- mtype 0 mag 80 and 81 depend on the local player's map coordinates. The resolver requires those coordinates and returns null if they are absent.

The resolver returns only a source library component and base frame. It does not invent frame count, frame time, movement, collision, target tracking or render layer. Component filenames not proven by the current Data inventory remain symbolic.

Verified fixed-position `TNormalDrawEffect` call sites:
- ClMain type 0: empty branch, no effect.
- ClMain type 1: `g_WMons[14]`, base 410, 6 frames, 120 ms, non-blended.
- ClMain type 2: `g_WMagic2Images`, base 670, 10 frames, 150 ms, non-blended.
- ClMain type 3: `g_WMagic2Images`, base 690, 10 frames, 150 ms, non-blended.
- AxeMon flying-spider death call: `g_WMons[12]`, base 1420, 20 frames, actor-supplied `m_dwFrameTime`, blended.

These are fixed-position effects only. Flight, movement, collision and target tracking are outside the current MagicEntity scope.

## Frame-clock behavior

The second-priority original repository's Android port Hum renderer uses elapsed-time accumulation:
- `MirMapRenderer.drawPlayer()` computes `steps = elapsed / frameDuration`, advances by all complete steps, and retains the accumulated timestamp.
- `VirtualJoystick.WalkRunState` provides 120 ms walk and 72 ms run intervals; idle is 200 ms.

`PortFrameClock` implements this for Hum idle/walk/run. For actions absent from the Android port, the second-priority original client uses strict `GetTickCount delta > ftime`, advances one frame, then resets the timestamp:
- Additional Hum actions: `Actor.pas`.
- Monster actions: `Actor.pas` / `AxeMon.pas`.
- Fixed Magic effects: `magiceff.pas:TNormalDrawEffect.Run`.

`OriginalFrameClock` implements that fallback boundary. Choreographer and Swappy schedule display opportunities only and do not determine animation frame numbers.

## WIL/WIX and compressed variant boundary

The standard preview reader supports observed `#ILIB/#INDX` WIL/WIX pairs, prefers embedded RGBQUAD palettes, and falls back only to same-stem `.PAL` files of exactly 768-byte RGB or 1,024-byte RGBQUAD. It supports indexed 8-bit pixels and validated little-endian RGB565 16-bit input. It selects packed or DWORD-aligned row stride per frame from the physical record boundary, because the primary source uses DWORD-aligned rows while the inspected second-priority LFS samples include tightly packed 8-bit records.

The auxiliary `wmM2Zip.pas` reference describes a separate compressed `WIL/WZX` variant: a 16-byte `TWZImageInfo` header, `nSize` compressed payload and zlib decompression. The inspected Data inventory contains WIL/WIX pairs and no WZX index files; WIL/WZX compressed support is not claimed by the current standard WIL/WIX reader. A matching WIL/WZX sample is required before implementing and validating that separate path.

## Client/server simulation boundary

GameScheduler sends business commands only: SELECT_ENTITY(row), PLAY_ACTION(action), PLAY_MONSTER_ACTION(action), SET_MONSTER_DIRECTION(0..3), and SPAWN_FIXED_MAGIC_EFFECT(type, mapX, mapY). It never sends WIL indices, frame numbers, frame timing, direction stride or decoded bitmaps. The client resolves all local action and asset data.
