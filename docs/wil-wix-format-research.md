# WIL/WIX format research (implementation gate)

Status: research only. This document deliberately does not claim that the user's 10th-anniversary assets have been decoded.

## Confirmed from independent legacy references

- A legacy WIX layout is described as a 44-byte title/header, a little-endian 32-bit image count, then one little-endian 32-bit position per image. The public `wix-parser` project documents this layout and exposes the title and offset array: https://github.com/XadillaX/wix-parser
- A Mir2 client header declaration in `WHWilImage.h` defines a packed legacy WIL header as 40 title bytes plus a 32-bit image count. Its legacy image record contains 16-bit width, height, PX, PY, then a 32-bit image length (12 bytes under pack(1)).
- The same header declares a distinct newer layout: compression field, 20-byte title, version, image count; its image record additionally contains shadow flag and shadow offsets. This is not interchangeable with the legacy record.
  Source: https://github.com/legend176/LegendOfMir2_VC/blob/master/LegendOfMir2_Client/WindHorn/WHWilImage.h
- The corresponding `WHWilImage.cpp` shows a significant mode distinction: when its `bComp` flag is true, image bytes begin after the full 12-byte `WILIMAGEINFO`; when false, image bytes begin after the first 8 bytes (the DWORD image-length field is not part of the uncompressed pixel payload). This is reference-client behavior, not proof of the target client's selected mode.
  Source: https://github.com/legend176/LegendOfMir2_VC/blob/master/LegendOfMir2_Client/WindHorn/WHWilImage.cpp
- Published Mir2 format notes also describe a 44-byte WIX header/count/offset array and palette-bearing WIL files, but discuss multiple historical variants. They are secondary references, not proof of the target client variant: https://www.cnblogs.com/D7mir/p/17156183.html

## Consequences for this project

1. Do not infer a single universal WIL header or image-record size from the extension.
2. Parse WIX count and offsets with bounds checks: count must fit the file, offsets must be non-negative/valid for the paired WIL, and each record must fit before any pixel allocation.
3. Treat the WIL legacy 12-byte record and newer shadow-bearing record as separate candidates. Select a variant only after matching header fields and actual file bounds against target assets.
4. Do not infer that imageLength equals width × height for every asset. Validate the payload size and compression mode before decoding.
5. Palette placement/encoding remains unverified for the target set. The project requirement remains embedded palette first; external .pal is fallback only for the explicitly accepted 768-byte RGB or 1024-byte RGBQUAD forms.
6. WILI remains rejected. No parser should silently treat a WILI signature as legacy WIL.
7. Until target sample files are available for byte-level validation, keep unsupported layouts blocked and report the unsupported variant rather than rendering guessed pixels.

## Current code boundary and known gap

`app/src/main/cpp/wil_decoder.cpp` currently reads an 8-byte frame prefix (width, height, hotX, hotY) and treats bytes immediately after it as uncompressed indexed-8 or RGB565 pixel data. It does not parse or decode the compressed 12-byte legacy record, the newer shadow-bearing record, or a compression stream. Its synthetic native fixture also uses only the 8-byte/uncompressed layout.

This is narrower than the independent reference-client implementation above, which distinguishes compressed and uncompressed payload offsets. Therefore the current decoder must be described as an uncompressed-layout candidate only; it must not claim general legacy WIL support. Before widening support, obtain a real target WIL/WIX sample and verify its header, record prefix, payload length, palette, and decoded pixels against a known-good viewer/client.

WIX offsets must be treated as an index table, not as a sorted physical record list. The sampled `ui1.wix` has out-of-order offsets. The decoder currently scans all WIX entries to find the next physical offset for bounds checking. A host-native regression fixture deliberately reverses two WIX entries and verifies both decoded RGBA frames; this test runs in Android CI before APK assembly.

Passing the synthetic index-order regression does not establish compatibility with unprovided 10th-anniversary resources, compressed variants, action timing, or animation-table semantics.
