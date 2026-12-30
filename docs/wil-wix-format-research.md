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

`app/src/main/cpp/wil_decoder.cpp` currently only detects the four-byte WILI marker and labels other readable files as the legacy candidate. It does not parse WIX offsets, WIL headers, palettes, image records, compressed payloads, or RGBA pixels. This status must remain visible in the app until those stages are implemented and tested against real target files.
