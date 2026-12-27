# WIL/WIX parser support boundary

## Supported format families

The parser keeps two distinct known WIL/WIX families separate. It also detects
but does not decode the observed `WILI` variant.

### 1. Delphi `TWMImageHeader` / `TWMIndexHeader` family

Verified from `GameOfMir/MirClient/WIL.pas` and `wmUtil.pas` at commit
`98711dad31567d9a7e272956f6c5a2487000848`.

- `TWMImageHeader` contains Delphi `String[40]`, then ImageCount, ColorCount,
  PaletteSize and VerFlag. The short-string title occupies 41 bytes; integer
  fields align so ImageCount is at byte 44 and VerFlag is at byte 56.
- The Delphi loader reads a 256-entry `TRgbQuad` palette. For legacy files
  (VerFlag = 0), it rewinds four bytes and the palette starts at byte 56. For
  current files (VerFlag != 0), the palette starts at byte 60.
- `TWMIndexHeader` has IndexCount at byte 44. The index table starts at byte 48
  for legacy files and byte 52 for current files.
- `TWMImageInfo` is 12 bytes in the current layout; the legacy loader reads
  `SizeOf(TWMImageInfo) - 4`, i.e. 8 bytes. The first four signed 16-bit fields
  are width, height, px and py.
- `WidthBytes(width)` is `((width * 8 + 31) / 32) * 4`: indexed 8-bit pixels
  with DWORD-aligned rows. The source sets transparent color index 0 and copies
  rows bottom-up.

### 2. Literal anniversary `#ILIB/#INDX` family

This is kept as a separate compatibility path from the existing
`android-engine/app/src/main/cpp/NativeEngine.cpp` implementation in this
repository; its offsets must not be confused with Delphi's Pascal-string header.

- Literal `#ILIB` / `#INDX` signatures.
- WIL palette begins at byte 56; WIX offset table begins at byte 48.
- Version field is read at WIL byte 40. Record size is 12 bytes when it is zero,
  otherwise 8 bytes.
- ColorCount selects 8-bit indexed pixels or 16-bit RGB565 pixels when greater
  than 256. Rows are DWORD-aligned and decoded bottom-up.
- WIX index count is checked against the WIL image count; offsets and payloads
  are bounds-checked.

### Shared drawing semantics

Original `Actor.pas` places frames at `dx + px`, `dy + py`. The GLES renderer
uses this positive-offset rule; it does not subtract the offsets.

## Automated fixture coverage

The native host test generates small fixtures for Delphi legacy/current layouts,
anniversary indexed-8 and RGB565 layouts, checks dimensions, offsets, transparency
and decoded pixel colors, and confirms that WILI is rejected with a specific
diagnostic. GitHub Actions runs this test before the Android build.

## Real-resource edge case

The checked-in WEMADE resource set includes several valid final 1x1 sprites whose
pixel byte is present but whose unused trailing DWORD row-padding bytes are
omitted at end-of-file. The parser validates the complete pixel payload
(`stride * (height - 1) + width * bytesPerPixel`) and zero-fills only the
missing trailing padding during decode. This prevents one final padding omission
from making an otherwise readable library unavailable.

## Explicitly not implemented

The observed `WILI` signature is detected and rejected with a diagnostic. Its
header and paired index/record layout have not yet been established, so it is
intentionally not treated as either supported family.

Actual ten-year resource-set validation remains pending. Synthetic fixture tests
and compilation do not prove that every supplied resource pair uses one of these
known layouts.

## Source references

- [Delphi WIL.pas](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/MirClient/WIL.pas)
- [Delphi wmUtil.pas](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/MirClient/wmUtil.pas)
- [Delphi Actor.pas](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/MirClient/Actor.pas)
- [Existing Android NativeEngine.cpp](https://github.com/we309608566/liangzi/blob/main/android-engine/app/src/main/cpp/NativeEngine.cpp)


## Validation against the real repository asset bundle (2026-12-27)

The Git LFS asset bundle was fetched from `we309608566/mir2` using the
`mir2-map-rendering-assets` workflow artifact (run
[52132659598](https://github.com/we309608566/mir2/actions/runs/52132659598)).
The downloaded files were checked against the LFS object IDs in the source
repository; the two Magic WIL files match exactly:

| File | Image count | SHA-256 |
|---|---:|---|
| `Data/Magic.wil` | 4,010 | `be46a0258349b26db9ba7dba595abac1f0767d52fef11d9f508e704f2f6deaac` |
| `Data/Magic2.wil` | 1,410 | `f4fbfeb5bc02710d5566d2d2b03856291fd583526f5efa3e2d3465fd26b0e86c` |

The paired WIX tables have the same respective index counts. The supported
`#ILIB/#INDX` header, palette, index table and selected frame records were
checked from the actual files. All frames in these configured ranges have
valid offsets, dimensions and complete pixel bytes:

- Magic 1660–1679 (20 frames)
- Magic 1800–1809 (10 frames)
- Magic 3850–3869 (20 frames)
- Magic2 920–939 (20 frames)
- Magic2 1010–1029 (20 frames)

Representative frames were decoded from the actual palette-indexed pixel data.
This is file-level decode validation; it does not claim Android-device rendering
or animation timing has been visually accepted.
