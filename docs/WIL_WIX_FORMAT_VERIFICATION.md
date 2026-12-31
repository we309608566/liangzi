# WIL/WIX format verification — 10th-anniversary Hum sample

## Evidence

The sample was fetched from the we309608566/mir2 repository's Git LFS workflow artifact mir2-hum-lfs-real-sample (workflow run 52845517524). It contains the actual LFS object, not the 133-byte Git LFS pointer.

| File | Size | SHA-256 |
|---|---:|---|
| Data/Hum.wil | 52,464,856 bytes | d66f7b4cf1d69d713a8e12f66b5c90e7fa7634be0f6fedb1145a9deae3f24604 |
| Data/Hum.WIX | 57,648 bytes | 384f3f1a85b1c1e5c1a68006a5a837a80a742918143d5bfd3bb4ea413099492a |

The source workflow validates all 14,400 Hum records against the WIX boundaries and passed. The APK project must still run its own unit/build checks after each code change.

## Verified layout for this sample

### WIL

- Signature: #ILIB v1.0-WEMADE Entertainment inc.
- Version flag: little-endian 32-bit value at byte 40; this sample is non-zero (0x00403D29).
- Frame count: little-endian 32-bit value at byte 44 (14400).
- Color count: little-endian 32-bit value at byte 48 (256).
- Palette size: little-endian 32-bit value at byte 52 (1024).
- Palette data starts at byte 56; the first frame starts at byte 1080.
- Frame header for this non-zero version flag is 8 bytes: signed little-endian width, height, hotX, hotY.
- Pixel payload in this sample is tightly packed 8-bit palette indices (width × height bytes); do not apply per-row DWORD padding.

### WIX

- Signature: #INDX v1.0-WEMADE Entertainment inc.
- Frame count: little-endian 32-bit value at byte 44 (14400).
- Absolute WIL frame offsets: little-endian 32-bit entries beginning at byte 48.

## Boundary examples

- Frame 0: offset 1080, dimensions 60×71, next offset 5348. Record size is 4268 bytes = 8-byte header + 4260 pixel bytes.
- Frame 604: dimensions 1×1, next record begins 9 bytes later. This proves that the sample's indexed payload is tightly packed; a 4-byte aligned row pitch would cross the WIX record boundary.
- The complete source-workflow check confirms every frame's dimensions and width × height indexed payload fit its indexed boundary.

## Implementation boundary

WilWixLoader currently reads this verified 8-bit indexed variant and preserves the palette bytes plus hotX/hotY. It does not infer action sequences, direction order, animation timing, or sprite layering. Those remain separate client-side action-table research tasks. Other WIL variants (including 16-bit records or zero-version headers) must be validated against their own real samples before being enabled.
