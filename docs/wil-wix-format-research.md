# WIL/WIX format research (implementation gate)

Status: research only. This document deliberately does not claim that the user's 10th-anniversary assets have been decoded.

## Confirmed from independent legacy references

- A legacy WIX layout is described as a 44-byte title/header, a little-endian 32-bit image count, then one little-endian 32-bit position per image. The public `wix-parser` project documents this layout and exposes the title and offset array: https://github.com/XadillaX/wix-parser
- A Mir2 client header declaration in `WHWilImage.h` defines a packed legacy WIL header as 40 title bytes plus a 32-bit image count. Its legacy image record contains 16-bit width, height, PX, PY, then a 32-bit image length (12 bytes under pack(1)).
- The same header declares a distinct newer layout: compression field, 20-byte title, version, image count; its image record additionally contains shadow flag and shadow offsets. This is not interchangeable with the legacy record.
  Source: https://github.com/legend176/LegendOfMir2_VC/blob/master/LegendOfMir2_Client/WindHorn/WHWilImage.h
- Published Mir2 format notes also describe a 44-byte WIX header/count/offset array and palette-bearing WIL files, but discuss multiple historical variants. They are secondary references, not proof of the target client variant: https://www.cnblogs.com/D7mir/p/17156183.html

## Consequences for this project

1. Do not infer a single universal WIL header or image-record size from the extension.
2. Parse WIX count and offsets with bounds checks: count must fit the file, offsets must be non-negative/valid for the paired WIL, and each record must fit before any pixel allocation.
3. Treat the WIL legacy 12-byte record and newer shadow-bearing record as separate candidates. Select a variant only after matching header fields and actual file bounds against target assets.
4. Do not infer that imageLength equals width × height for every asset. Validate the payload size and compression mode before decoding.
5. Palette placement/encoding remains unverified for the target set. The project requirement remains embedded palette first; external .pal is fallback only for the explicitly accepted 768-byte RGB or 1024-byte RGBQUAD forms.
6. WILI remains rejected. No parser should silently treat a WILI signature as legacy WIL.
7. Until target sample files are available for byte-level validation, keep `WilDecoder` as a detector/stub and report the unsupported variant rather than rendering guessed pixels.

## Current code boundary

`app/src/main/cpp/wil_decoder.cpp` currently parses the sampled legacy header, validates paired WIL/WIX counts and file bounds, reads indexed-8/RGB565 frame payloads, and converts them to RGBA. It rejects the `WILI` marker. These supported layouts are empirical observations from the bundled legacy samples, not a universal format claim and not proof that every 10th-anniversary asset uses the same variant.

WIX offsets must be treated as an index table, not as a sorted physical record list. The decoder validates each frame using that frame's own dimensions and pixel format against the WIL file size. It must not use the next WIX table entry as a record boundary: the sampled `ui1.wix` has out-of-order offsets. A host-native regression fixture deliberately reverses two WIX entries and verifies both decoded RGBA frames; this test runs in Android CI before APK assembly.

The Android app must continue to report unsupported variants or failed validations explicitly. Passing the synthetic index-order regression does not establish compatibility with unprovided 10th-anniversary resources, compressed variants, action timing, or animation-table semantics.
