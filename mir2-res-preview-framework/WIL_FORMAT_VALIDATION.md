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
