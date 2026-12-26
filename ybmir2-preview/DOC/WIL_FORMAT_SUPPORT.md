# WIL/WIX parser support boundary

## Implemented in this branch

The native parser currently implements the paired `#ILIB` / `#INDX` layout documented by the existing Android resource reader in this repository:

- WIL header: 56 bytes; palette begins at byte 56 and occupies 1024 bytes.
- WIX header: 48 bytes; image count is read at offset 44; 32-bit offsets follow the header.
- Sprite record size: 12 bytes when the WIL version flag at offset 40 is zero, otherwise 8 bytes.
- 8-bit indexed pixels use palette entries; palette index zero is transparent.
- 16-bit pixels are decoded as RGB565; zero is transparent.
- Sprite rows are read bottom-up and emitted as top-down RGBA.

Every offset, record, dimension, stride, and payload length is checked before allocation or read.

## Explicitly not implemented

The observed `WILI` signature is detected and rejected with a diagnostic. Its header and paired index layout have not yet been established, so it is intentionally not treated as `#ILIB` or any other guessed layout.

This parser does not derive action groups from WIX. WIX provides image offsets, not semantic action names or group boundaries. Group definitions must come from verified INI/source configuration or user-supplied exact parameters.
