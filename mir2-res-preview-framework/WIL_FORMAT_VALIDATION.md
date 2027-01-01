# WIL/WIX format validation

## Real sample used

Highest-priority Android migration source: `we309608566/mir2`, branch `android-client-rebuild`, pinned commit `1e306daad5c380ed41c20e3cb40b6f80bf9091c`. The checked-in `android/app/src/main/java/com/mir2/android/WilLibrary.kt` has blob SHA `4e66784b10c973eef99e562de3f42208836bb57a`; the exact same blob is present at sample-validation commit `01043bc8557d29cdc2fb4d520bdaf6c7e752e160`. The real LFS sample bytes were exported by workflow run [52845517524](https://github.com/we309608566/mir2/actions/runs/52845517524), artifact `mir2-hum-lfs-real-sample`.

| File | Size | SHA-256 |
|---|---:|---|
| `Data/Hum.wil` | 52,464,856 bytes | `d66f7b4cf1d69d713a8e12f66b5c90e7fa7634be0f6fedb1145a9deae3f24604` |
| `Data/Hum.WIX` | 57,648 bytes | `384f3f1a85b1c1e5c1a68006a5a837a80a742918143d5bfd3bb4ea413099492a` |

## Verified facts from the binary

- WIL signature: `#ILIB`; WIX signature: `#INDX`.
- WIL and WIX both declare 14,400 image entries.
- Embedded palette: 256 colors, 1,024 bytes.
- The #ILIB version field is non-zero; the record header used by these Hum frames is 8 bytes.
- WIX offsets are strictly increasing.
- All 14,400 frame dimensions are valid; maximum observed dimensions are 128×117.
- For every frame, `offset + 8 + width × height` equals the next WIX offset (or the WIL file end for the final frame).
- Applying BMP/DIB four-byte row alignment would cross the next WIX record boundary for 552 frames. Example: frame 604 is 1×1 and has exactly one pixel byte after its 8-byte record header; a four-byte padded row would overrun the next frame.

Auxiliary-source cross-check only: `we309608566/mir2-applem2` `GameOfMir/WIL/WIL.pas` defines `WidthBytes(nBit, nWidth) = (((nWidth * nBit) + 31) shr 5) * 4`, and `wmM2Def.pas` uses that DWORD-aligned stride for both 8-bit and 16-bit rows. The actual LFS samples from the highest-priority `we309608566/mir2` artifact, however, contain tightly packed 8-bit records: for the affected frames, `8-byte header + width × height` equals the next physical WIX boundary, while the DWORD-aligned payload would cross it.

`WilLibrary` now resolves row stride per frame from the actual available payload bytes between the frame pixel offset and the next physical record boundary. Exact packed and exact DWORD-aligned layouts are both accepted; if a record has extra trailing space and both layouts fit, the highest-priority Android port's DWORD-aligned layout is preferred. This preserves the primary port's row-layout preference where the physical boundary is inconclusive, while decoding exact packed 8-bit records without reading across a record boundary. The highest-priority `we309608566/mir2` `android-client-rebuild` branch explicitly identifies itself as the 10th-anniversary Android resource/rendering port. Its checked-in `WilLibrary.kt` uses DWORD-aligned rows; that source implementation is not blindly copied where the same repository's real LFS sample boundaries prove a packed row layout. The byte-level sample evidence is authoritative for decoding those specific records. The port's scene/action behavior remains the primary implementation reference. The parser's observed #ILIB/#INDX path is validated against those samples; any different phone-local file variant must still be checked by its own signature and record boundaries.

## Current implementation safeguards

- Accepts only the observed `#ILIB/#INDX` or standard `WEMA1/WEMA1` WIL/WIX signatures; rejects `WILI`, `WIXI`, and any unknown five-byte signature before interpreting offsets.
- Hum body and weapon 600-frame group discovery calls `WilLibrary.hasValidFrame`, which checks dimensions, the next physical WIX record boundary, row stride and complete pixel payload without allocating a bitmap; a valid-looking header with truncated pixels cannot make a group playable.
- Prefers the embedded RGBQUAD palette for indexed frames; when absent, accepts only a same-stem external `.PAL` file of exactly 768-byte RGB or 1,024-byte RGBQUAD.
- Uses 8-bit indexed pixels when color count is 256 or less.
- 16-bit frames use the highest-priority `we309608566/mir2` Android port's little-endian RGB565 input layout; a real Weapon3 frame is included as a compact test fixture.
- Streams one row at a time and enforces a decoded-frame byte limit.
- Validates each frame payload against the next non-empty WIX boundary, skipping empty index slots, not merely against the end of the WIL file.
- Decoded-frame cache is access-order LRU with a 32 MiB retained-bitmap byte budget; renderer receives private copies so GPU upload can recycle them safely.
- Host validator: `tools/verify_wil_wix.py`.
- Unit tests cover packed and DWORD-aligned row pitch selection, WIX boundary arithmetic, real Weapon3 RGB565 frame metadata/pixel expansion, and explicit WILI/WIXI rejection. `WilLibraryRealFrameTest` additionally runs the Android Kotlin `WilLibrary.frameInfo` path against the compact real Weapon3 fixture and asserts its 17×8 dimensions, px/py offsets, 36-byte DWORD row stride, 16-bit pixel width and physical WIL offset.

## 16-bit validation status

The real Weapon3 RGB565 sample and its compact frame-0 test fixture are documented below. The validated on-disk 16-bit input is little-endian RGB565. The original renderer converts RGB565 to an A1R5G5B5 texture; this Android reader expands the source words to ARGB8888. A4R4G4B4 and A8R8G8B8 on-disk inputs remain unsupported without a matching sample.


## Additional real Magic / Magic2 samples

Source: the same 10th-anniversary client Data repository, Resource Inspection Bundle workflow run 52806278488, artifact mir2-client-sample-assets.

| File | Size | SHA-256 |
|---|---:|---|
| Data/Magic.wil | 34,117,268 bytes | be46a0258349b26db9ba7dba595abac1f0767d52fef11d9f508e704f2f6deaac |
| Data/Magic.WIX | 16,088 bytes | 7f95ff7ba4add42157e10eb0d43ee7c77fd3c5ac3ea1183e39971066a40dfc91 |
| Data/Magic2.wil | 35,211,148 bytes | f4fbfeb5bc02710d5566d2d2b03856291fd583526f5efa3e2d3465fd26b0e86c |
| Data/Magic2.WIX | 5,688 bytes | bc7c22bbf036796eb0b03a68f802e177acb661436ee052cfb558adbaefbab265 |

Binary inspection results:
- Magic: #ILIB/#INDX, 4,010 WIL/WIX entries, 256 colors, 1,024-byte embedded palette, non-zero version, 8-byte frame headers, 8-bit indexed pixels, maximum frame dimensions 564×472. All packed frame payloads fit within their next WIX boundary.
- Magic2: #ILIB/#INDX, 1,410 WIL/WIX entries, 256 colors, 1,024-byte embedded palette, non-zero version, 8-byte frame headers, 8-bit indexed pixels, maximum frame dimensions 999×997. All packed frame payloads fit within their next WIX boundary.
- Magic2 frames 670–679 and 690–699 are valid image records used by the two fixed-effect preview controls. All 20 actual WIL records were checked for valid headers, dimensions and payload containment within their next physical WIX boundary. Frame 670 is 60×82 with px/py = -14/-46; frame 690 is 140×142 with px/py = -38/-117. Their actual pixel payloads were decoded and visually inspected. Frames 680–689 are valid but only 4×1 pixels; they are not included in either effect sequence.

These samples confirm that the per-record row-stride selector handles both Magic libraries' real headers and packed 8-bit record boundaries. The separate Weapon3 sample below validates the 16-bit RGB565 path.

## Real monster, hair and effect samples

Source: the 10th-anniversary client Data repository `we309608566/mir2`, Resource Inspection Bundle workflow run `52806278488`, artifact `mir2-client-sample-assets` (artifact SHA-256 `74357f449914b24669baff3f31375f3e0be908e5e27f0ba6b190f6d7e2ddf222`). The actual LFS files were extracted and checked read-only with the same WIL/WIX structural validator. The artifact's 104-file `SHA256SUMS.txt` manifest was independently checked; all 104 hashes match the extracted files.

| Pair | WIL bytes | WIL SHA-256 | WIX SHA-256 | Frames | Max dimensions | 4-byte padded rows crossing next record |
|---|---:|---|---|---:|---:|---:|
| Mon1 | 3,819,772 | `a9195961fa489f5555b064e57d1887e74f1173da13476970fe0422871d7a9f8a` | `9695a5661a1d294b9e843390eda8ed210d4c8eaecfbf39db654b75016ccac734` | 1,086 | 192×152 | 352 |
| Mon2 | 2,335,126 | `cc0e72f7d49eaca32934ae79d2c339d46c33cff88d848a70a043b5228b50820b` | `2ecb05ff0ab3dd6c3b290071c67f93e1977cd928c6942a2988739fab5f9d4521` | 490 | 180×134 | 66 |
| Mon3 | 28,105,650 | `5af297556364dfaa8fa402e0ec7e4a7a6b6fee48949bbb5be0b30e5ccf98b276` | `bf0d554e7bbca761c0132cf9ce4425c4d9a71640192d15ff56b7de9283aaed0f` | 3,690 | 640×383 | 162 |
| Mon10 | 12,306,440 | `830c9f76436204820a947747c2570b01c208f2450190e7e625973becfbed54cc` | `4a3955a892753829f4075cd78c308e32a9ae02f451147d5b0887338dddd3ee1f` | 1,440 | 200×222 | 196 |
| Hum | 52,464,856 | `d66f7b4cf1d69d713a8e12f66b5c90e7fa7634be0f6fedb1145a9deae3f24604` | `384f3f1a85b1c1e5c1a68006a5a837a80a742918143d5bfd3bb4ea413099492a` | 14,400 | 128×117 | 552 |
| Hair | 564,512 | `ae377f1529913d97f0ff9ba25c94352fc348490a99d291adc2e821fbb3180927` | `4efb8372a1338d673941c224a926440106662d18db381e8cd078ab0598d4fed0` | 3,600 | 32×36 | 0 |
| Effect | 10,543,352 | `f8f196d72c5cc28e5d897547e797077be78cd952860a9065dfa5efff8ad268f3` | `061d460520bae0705e7ea71151f3a7ebfc233ce258baa12b02d48965e1beec7b` | 923 | 348×281 | 412 |
| Weapon | 39,315,292 | `44b604dac6bf3dd5739bcb37cdce55d72879f09d7576d091c7ac717e63bc0e1e` | `40c9a5384a53ce10aaaeae11e56c78168f64e616a0378c0385cd2df7ab6ff6dd` | 45,600 | 104×101 | 0 |
| Weapon2 | 26,650,452 | `bd1dce9bda5d59581c1da9ae5c1c963d5bbca9dabb81d92d42736bd157916698` | `54d2cfd0c537296afca1467bc02c7baf3e85c6f7c4d1fb30937ddd5821b38f9d` | 16,800 | — | — |

All nine listed pairs use `#ILIB/#INDX`, 256 colors, a 1,024-byte embedded palette, an 8-byte frame header and 8-bit indexed pixels. Every packed frame payload fits inside its next WIX record boundary. These real samples independently confirm that four-byte row alignment is incorrect for Mon1, Mon2, Mon3, Mon10 and Effect; packed rows are required.

Hum.WIX declares 14,400 entries, i.e. 24 × 600; original `GetWHumImg` maps Dress 0..23 to the first Hum library and the preview indexes those body frames as `600 × dress + humFrame`. Hair.WIX declares 3,600 entries; original `Actor.pas` computes `600 × (hairStyle×2 + sex) + CurrentFrame`, yielding three 600-frame styles per sex. Style 0 is no hair. The primary Android port's `hairIndex=1200+frame` is style1/sex0 under this original mapping. Body and hair retain their independent WIL px/py anchors in the GL renderer.

Second-priority original `lzxsz/MIR2` `ClMain.pas:GetWWeaponImg` (pinned commit `98711dad31567d9a7e272956f6c5a2487000848`) is authoritative for weapon library selection because the highest-priority Android port does not yet implement weapon composition. It computes `FileIdx = (Weapon - sex) div 2`; values below 100 use the single `g_WWeaponImages` component, whose `Share.pas` binding is `Data/Weapon.wil`, and frame index `600 × Weapon + nFrame`. Values >=100 load `.\Graphics\Weapon\<FileIdx>.wil` and use `600 × sex + nFrame`. The repository's `Data/Weapon2.wil` and `Data/Weapon3.wil` pairs are real files but are not selected by this function; they must not be substituted for `g_WWeaponImages`. The auxiliary `mir2-applem2` multi-array `g_WWeapons[0..3]` mapping conflicts with the second-priority original source and is not used. The original `WORDER[sex, humFrame]` table independently controls whether the weapon is drawn behind the body or in front of the hair.


## Real 16-bit RGB565 samples

The same highest-priority anniversary-client artifact contains seven `colorCount=65536` libraries. The auxiliary `mir2-applem2` WIL source uses `WidthBytes(16, width)` for these records and converts 16-bit source words to the A1R5G5B5 texture format; the Android preview currently validates little-endian RGB565 expansion and selects DWORD-aligned rows when the physical record boundary confirms that layout. The following actual files were inspected; every packed and aligned payload remained within its next WIX offset, while the aligned payload size exactly matched the next offset for the indicated number of frames.

| Pair | WIL bytes | WIL SHA-256 | WIX SHA-256 | Frames | Max dimensions | DWORD-aligned exact frames |
|---|---:|---|---|---:|---:|---:|
| HumEffect2 | 88,027,700 | `b856d63a813c557b4b3ceec455086f8bf45c13fad2ca3746920f74ec2f357586` | `c73589bd2b091b5f8c42af74263afb418e64a72a02b10fa2fd814126985e3aec` | 8,400 | 202×207 | 5,633 |
| magic7 | 28,648,488 | `432966a5b8588ac4cf24000f60d21b7276f27062c8456cb21535dddaa61a8f3e` | `dc3e149cdfad96b4d0cc9e254d15aacace5fea07f98805c4f48db7275c5193f0` | 890 | 800×997 | 890 |
| Magic8 | 78,344,664 | `4cd1cda1b8e993f94ee13eb1cbdc60ffee989cb5df2bbb62a76d948cfa7d9180` | `e164fd858e3fb37bfd38217fddde46f4f82f9334e682b294c267202441d8a919` | 2,510 | 485×825 | 2,510 |
| npc2 | 2,601,472 | `4db1dfea9047077dbdb73dfd3defdce86b9019edaf429b332a12aabd368a1db4` | `43707057a8ed9cb537e07d481c0ec652813b33e64e02c7536ef884aab34a49e6` | 640 | 120×141 | 640 |
| Weapon3 | 9,988,064 | `63bb83b6fe19c720a764948b9b790f3b9166f1f02a9aa39eb0c9963a335aecd7` | `cbd651f992be6e85539f03e7958e788e5c4e24805bef4e926dd8e4e260bfdc44` | 6,000 | 103×103 | 2,888 |
| stateitem | 4,811,144 | `4f42efc1beea2d4e44f74096b30f4c648b341996949312720faa13eef1dc0078` | `8ff73e91d4230422e9b9aa7453fc800376fa6cc72a776066ea0806cdad91717d` | 2,550 | 168×231 | 1,893 |
| ui1 | 67,335,116 | `89f201fe93edb3f7ea524bb3ecadf5558f62ce734411cf83d0f8bde47a91d21b` | `593c6f02a602618d825fbb7d5676351b9422a6d44730237c8160500ab48c6308` | 1,690 | 800×600 | 1,053 |

The decoder now selects 1 byte/pixel for 256-color indexed libraries and 2 bytes/pixel for 65,536-color libraries. For 16-bit libraries, row pitch is now strictly DWORD-aligned as in the anniversary decoder; an apparent packed RGB565 payload is rejected because no source sample validates that alternative. Packed-vs-aligned selection remains boundary-driven only for indexed 8-bit records, where the real Hum 1×1 frame proves a one-byte payload. Indexed rows use the per-record physical-boundary-selected stride (packed for the inspected 8-bit samples, DWORD-aligned when confirmed); 16-bit RGB565 rows use the source DWORD stride when confirmed by the record boundary. RGB565 expands 5/6/5 channels to ARGB8888 and treats a zero word as transparent. No other 16-bit encoding is inferred.
## Full Data inventory pass and physical WIX boundaries

A complete pass over all 42 WIL/WIX pairs in the same source artifact found zero signature, image-count, dimension, frame-header, or pixel-payload boundary errors using the format-specific row stride above. All 42 use `#ILIB/#INDX`; color counts are exactly 256 or 65,536.

Important: WIX logical frame order is not always physical file-offset order. The WIX offsets are descending at 128 entries in HumEffect2, 1 in Prguse2, 3 in Prguse3, 6 in Weapon3, 7 in stateitem and 11 in ui1 (six libraries total). Treating the next WIX array element as the next record boundary would reject these real libraries. `WilLibrary` now builds a sorted, de-duplicated physical-offset index and uses binary search to find the next greater file offset, while preserving the original logical WIX index for frame lookup. `WilFormatTest` covers unsorted offsets and empty slots.

The full inventory includes ChrSel, Effect, Hair, Hum, HumEffect, HumEffect2, Magic/Magic2, magic3–magic7, Magic8, Mon1/2/3/10, npc/npc2, Objects/Objects2–Objects10/Objects13/Objects14, Prguse/Prguse2/Prguse3, SmTiles, stateitem, Tiles, ui1, Weapon/Weapon2/Weapon3.

The unit-test suite also exercises the standard (non-`#ILIB/#INDX`) WIL/WIX header branch with a synthetic 12-byte frame header and palette-end boundary, validates 768-byte RGB and 1,024-byte RGBQUAD sibling PAL fallback (and rejects every other size), verifies embedded palette precedence, validates a 16-bit RGB565 frame header, checks RGB565 channel expansion/transparent zero, and rejects WILI/WIXI, unknown WIL/WIX signatures, and unvalidated color depths.

## Real Weapon3 frame fixture

The Resource Inspection Bundle (workflow run 52806278488, artifact `mir2-client-sample-assets`) contains `Data/Weapon3.wil` (9,988,064 bytes, SHA-256 `63bb83b6fe19c720a764948b9b790f3b9166f1f02a9aa39eb0c9963a335aecd7`) and `Data/Weapon3.wix` (24,048 bytes, SHA-256 `cbd651f992be6e85539f03e7958e788e5c4e24805bef4e926dd8e4e260bfdc44`). It declares 6,000 frames with colorCount=65,536. Frame 0 is 17×8 with draw offsets (33,-20), and its original physical record occupies [1080,1376). The repository test fixture stores only that real frame record plus the original header/palette and a one-entry WIX index; its fixture SHA-256 values are recorded in the test resources. This validates real RGB565 header/row-payload boundaries without checking in or altering the original full client library.

## Primary Android-port scene asset index verification

The pinned high-priority source `android/app/src/main/java/com/mir2/android/MirSceneView.kt` at `we309608566/mir2@1e306daad5c380ed41c20e3cb40b6f80bf9091c` selects the following fixed frame indices. The actual `ChrSel.wil/.WIX` and `Prguse.wil/.WIX` from the resource artifact were checked against each referenced index and frame header:

- `ChrSel` (280 entries): frame 22 is 800×600; door frames 23–32 are 496×361; character sequences 40–55 and 80–95 are 300×360; frozen character frames 60–63 and 100–103 are 300×360.
- `Prguse` (1,770 entries): frame 65 is 800×600; server panel frame 256 is 308×450; button frames 66/67 are 76×33, 68 is 44×21, 69/70 are 120×21, and 72 is 56×20.

All listed WIX slots are populated and every referenced WIL record header/pixel payload remains within its next physical WIX record boundary. Actual pixel payloads for `ChrSel#22`, `ChrSel#40`, `ChrSel#80`, `Prguse#65` and `Prguse#256` were also decoded with the embedded RGBQUAD palette and bottom-up row order and visually inspected; the background, server panel and two character sprites are real, non-empty assets. The primary migration port's `MirSceneView` asset references therefore match real source data; this verifies these assets and dimensions, not a full visual comparison of the scene layout or an implementation claim about the current preview UI.
## Real Mon12 and Mon14 LFS payload verification

These two previously missing LFS payloads were fetched in an isolated workflow on branch `asset-fetch-mon12-mon14-20270101`, run `53192869003`, artifact `mir2-mon12-mon14-real-lfs-samples` (artifact SHA-256 `6ba904e6de88214b6adca8259528fd38c0d15ab727fb3991ce8743b1ebd5cfa2`). The workflow pulled only the two WIL objects from the same highest-priority repository and validated every frame against the corresponding WIX physical boundaries.

| Pair | WIL bytes | WIL SHA-256 | WIX bytes | WIX SHA-256 | Frames | Colors | Invalid frames |
|---|---:|---|---:|---|---:|---:|---:|
| Mon12 | 26,538,688 | `14451b341cd6f2c39d8b1b4d4e420f8f14f6b1d36457bd5b9ca60309de3af2c8` | 14,488 | `8ae2e55aa7074586bd8843cec0f4063905d11664df616d35a8cfec5ef6337f28` | 3,610 | 256 | 0 |
| Mon14 | 12,226,640 | `18c277042a2d84cd4b002ebe67b1434565e68cbabd5998490153e2bc7d3aaeb2` | 3,168 | `4484ce8f3488b811a74bf3c4a725680f01c3749f426c22015d0787f5c0d13a7c` | 780 | 256 | 0 |

Mon14 frames 410–415 (the fixed-effect type 0/1 sequence) are all populated and valid: dimensions range from 40×41 to 56×69, with their original per-frame hot offsets preserved. Mon12 frames 1420–1439 (the Race 36/37 death-effect sequence) are all structurally valid; frames 1420–1431 contain the large animated effect frames (128×167 up to 240×242), while frames 1432–1439 are 4×1 records. The 4×1 tail is real source data and is not silently trimmed from the original 20-frame sequence. Representative Mon14#410, Mon12#1420, Mon12#1431 and Mon12#1432 pixel payloads were decoded and visually inspected.
## Real anniversary LFS samples checked 2027-01-01

- Source repository: `we309608566/mir2`, pinned asset-fetch snapshot `993e03bebfdbd3b75fa33cb532d10fbf617bce85`; the successful source workflow run is `53192869003`, artifact `mir2-mon12-mon14-real-lfs-samples`.
- Exact sample hashes:
  - `Data/Mon12.wil`: `14451b341cd6f2c39d8b1b4d4e420f8f14f6b1d36457bd5b9ca60309de3af2c8`
  - `Data/Mon12.WIX`: `8ae2e55aa7074586bd8843cec0f4063905d11664df616d35a8cfec5ef6337f28`
  - `Data/Mon14.wil`: `18c277042a2d84cd4b002ebe67b1434565e68cbabd5998490153e2bc7d3aaeb2`
  - `Data/Mon14.WIX`: `4484ce8f3488b811a74bf3c4a725680f01c3749f426c22015d0787f5c0d13a7c`
- Both libraries have `#ILIB` headers, both indexes have `#INDX`, both use the 256-colour/1024-byte embedded palette layout and 8-byte frame records. WIL/WIX frame counts match: Mon12=3610, Mon14=780.
- Independent full-file physical-boundary audit: Mon12 3610/3610 valid frame payloads; Mon14 780/780 valid frame payloads. For MA12 (Mon12) and MA14 (Mon14), all 8 directions were checked for Stand, Walk, Attack, Struck, Die, Die-final and Death frame ranges: 56 direction/action checks per library, zero invalid or truncated frames.
- This is a real-file format/action-range audit performed against the downloaded LFS bytes. It does not yet constitute an Android-device playback test or a Kotlin instrumentation test against the full 38 MB source pair.


## Real anniversary Hum sample regression

- Header/decoder authority: highest-priority ten-anniversary Android client port `we309608566/mir2`, branch `android-client-rebuild`, pinned commit `1e306daad5c380ed41c20e3cb40b6f80bf9091c`, file `android/app/src/main/java/com/mir2/android/WilLibrary.kt`. It defines the `#ILIB` fixed 40-byte title + four little-endian Int32 fields and `#INDX` 44-byte title + count + absolute offsets.
- Sample provenance: the same pinned `we309608566/mir2` client artifact `mir2-hum-lfs-real-sample`. Original sample hashes: Hum.wil `d66f7b4cf1d69d713a8e12f66b5c90e7fa7634be0f6fedb1145a9deae3f24604`; Hum.WIX `384f3f1a85b1c1e5c1a68006a5a837a80a742918143d5bfd3bb4ea413099492a`.
- Actual Hum header values: `#ILIB`, version flag 4209961 (8-byte frame header), 14,400 entries, 256 colors, 1,024-byte embedded palette; WIX signature `#INDX`, 14,400 entries. All 14,400 physical records passed the independent boundary/payload validator. 13,848 records have widths divisible by four, where packed and DWORD row lengths are identical; the remaining 552 records are 1×1 frames with exactly one payload byte, proving that fixed DWORD stride would read three bytes across the next physical record boundary.
- Added a compact fixture extracted from the real Hum frame 0 (only WIL/WIX counts reduced to one; palette, frame bytes, offsets and header format retained) and an Android unit test that decodes it. Expected record: 60×71, anchor (8,-48), 8-byte record header, 60-byte row stride; a known opaque pixel is `0xffbda57b` and a known transparent pixel is zero.

- Added a second compact fixture from actual Hum frame 604, retaining its 1×1 header and single palette-index byte. The Kotlin and Python tests require a one-byte row stride and verify the decoded palette colour, covering the case that cannot be distinguished by the 60-pixel-wide frame 0.

### Kotlin regression fixtures for real monster WIL pixels

- Added compact single-record fixtures extracted byte-for-byte from the full LFS files above: Mon14 frame 410, Mon14 frame 730, and Mon12 frame 1420. Only the fixture WIL/WIX index count and selected logical slot were reduced to one for a small deterministic unit test; original 1080-byte WIL header/palette and the complete physical record bytes are retained.
- `RealMonsterWilPayloadTest` runs the production `WilLibrary` parser against those real records, verifies dimensions and hot offsets, and checks palette-decoded pixels: Mon14#410 `(10,10)=0xffa59484`; Mon14#730 `(18,17)=0xffcebd7b`; Mon12#1420 `(64,83)=0xff7722cc`.
- The original full-file SHA-256 values remain the provenance anchors above. These fixtures supplement, but do not replace, the 3,610/780 full-record audit.

## Exact real Hum first action-set inventory

Using the complete high-priority LFS objects from `we309608566/mir2@android-client-rebuild`, `Data/Hum.wil` SHA-256 `d66f7b4cf1d69d713a8e12f66b5c90e7fa7634be0f6fedb1145a9deae3f24604` and `Data/Hum.WIX` SHA-256 `384f3f1a85b1c1e5c1a68006a5a837a80a742918143d5bfd3bb4ea413099492a` were independently re-read. Logical WIX slots 0–599 are all non-empty and map to 600 unique physical records; their combined record spans total 1,923,044 bytes. This verifies that the real first Hum 600-frame set is complete in the primary source sample. The emulator smoke harness remains intentionally limited to the compact real frame fixture because the primary source repository is not accessible to the separate `liangzi` GitHub Actions token; no claim of full 600-frame playback on the emulator is made from that harness.
