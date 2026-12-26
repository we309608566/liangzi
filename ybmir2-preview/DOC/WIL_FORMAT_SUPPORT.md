# WIL/WIX parser support boundary

## Delphi layout verified from the authoritative source

The layout is grounded in `GameOfMir/MirClient/WIL.pas` and
`GameOfMir/MirClient/wmUtil.pas` at commit
`98711dad31567d9a7e272956f6c5a2487000848`.

- `TWMImageHeader` contains Delphi `String[40]`, then ImageCount, ColorCount,
  PaletteSize and VerFlag. The short-string title occupies 41 bytes; the integer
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
- Original drawing adds the frame offsets to the base draw coordinate:
  `dx + px`, `dy + py` (for example `Actor.pas` DrawChr). The GLES renderer
  now follows the same positive-offset rule; it does not subtract the offsets.

The native parser follows these two version-dependent header/record layouts.
It accepts the literal `#ILIB/#INDX` title form used by this branch and Delphi
Pascal short-string titles (length byte followed by printable title bytes).
It does not infer semantic action groups from WIX offsets.

## Automated fixture coverage

The native host test generates small WIL/WIX fixtures for both Delphi layouts,
checks dimensions, hot offsets, transparent palette index zero and decoded pixel
colors, and confirms that WILI is rejected with a specific diagnostic. The
GitHub Actions workflow runs this test before the Android build.

## Explicitly not implemented

The observed `WILI` signature is detected and rejected with a diagnostic. Its
header and paired index/record layout have not yet been established, so it is
intentionally not treated as a Delphi `TWMImageHeader` file.

Actual ten-year resource-set validation remains pending. A successful fixture
test and compile are not proof that every supplied WIL/WIX pair uses one of
these layouts.

## Source references

- [WIL.pas](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/MirClient/WIL.pas)
- [wmUtil.pas](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/MirClient/wmUtil.pas)
- [Actor.pas](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/MirClient/Actor.pas)
