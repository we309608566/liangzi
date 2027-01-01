# WIL/WIX format validation

## Real sample used

Source of truth: the 10th-anniversary client repository `we309608566/mir2`, workflow run [52845517524](https://github.com/we309608566/mir2/actions/runs/52845517524), artifact `mir2-hum-lfs-real-sample`.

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

This resolves an implementation inconsistency in the high-priority repository: its Python LFS smoke workflow validates tightly packed payloads, while the Kotlin `WilLibrary.rowBytes()` implementation used four-byte alignment. The Android port now follows the actual binary boundaries and the smoke workflow: `rowBytes = width × bytesPerPixel`, with an explicit check against the next WIX offset. No data is read across a frame boundary.

## Current implementation safeguards

- Explicitly rejects `WILI` and `WIXI` signatures.
- Uses the embedded RGBQUAD palette for indexed frames.
- Uses 8-bit indexed pixels when color count is 256 or less.
- 16-bit decoding is explicitly gated off until a real 16-bit source sample proves its pixel format; no RGB565 assumption is rendered.
- Streams one row at a time and enforces a decoded-frame byte limit.
- Validates each frame payload against the next non-empty WIX boundary, skipping empty index slots, not merely against the end of the WIL file.
- Decoded-frame cache is access-order LRU with a 32 MiB retained-bitmap byte budget; renderer receives private copies so GPU upload can recycle them safely.
- Host validator: `tools/verify_wil_wix.py`.
- Unit tests cover packed row pitch, WIX boundary arithmetic, and explicit WILI rejection.

## Still requiring a real sample

The 16-bit path has not yet been validated against a real 16-bit WIL/WIX pair and is therefore disabled at decode time. Do not infer RGB565, A4R4G4B4, A1R5G5B5, or any other 16-bit layout from the 8-bit Hum sample.


## Additional real Magic / Magic2 samples

Source: the same 10th-anniversary client repository, Resource Inspection Bundle workflow run 52806278488, artifact mir2-client-sample-assets.

| File | Size | SHA-256 |
|---|---:|---|
| Data/Magic.wil | 34,117,268 bytes | be46a0258349b26db9ba7dba595abac1f0767d52fef11d9f508e704f2f6deaac |
| Data/Magic.WIX | 16,088 bytes | 7f95ff7ba4add42157e10eb0d43ee7c77fd3c5ac3ea1183e39971066a40dfc91 |
| Data/Magic2.wil | 35,211,148 bytes | f4fbfeb5bc02710d5566d2d2b03856291fd583526f5efa3e2d3465fd26b0e86c |
| Data/Magic2.WIX | 5,688 bytes | bc7c22bbf036796eb0b03a68f802e177acb661436ee052cfb558adbaefbab265 |

Binary inspection results:
- Magic: #ILIB/#INDX, 4,010 WIL/WIX entries, 256 colors, 1,024-byte embedded palette, non-zero version, 8-byte frame headers, 8-bit indexed pixels, maximum frame dimensions 564×472. All packed frame payloads fit within their next WIX boundary.
- Magic2: #ILIB/#INDX, 1,410 WIL/WIX entries, 256 colors, 1,024-byte embedded palette, non-zero version, 8-byte frame headers, 8-bit indexed pixels, maximum frame dimensions 999×997. All packed frame payloads fit within their next WIX boundary.
- Magic2 frames 670–679 and 690–699 are valid image records used by the two fixed-effect preview controls. Frame 670 is 60×82 with px/py = -14/-46; frame 690 is 140×142 with px/py = -38/-117. Frames 680–689 are valid but only 4×1 pixels; they are not included in either effect sequence.

These samples confirm that the current 8-bit packed-row parser handles both Magic libraries' real headers and record boundaries. They do not validate any 16-bit WIL variant.
