# Legacy Mir2 WIL/WIX format notes (measured from client assets)

This note records the on-disk layout verified against the client files pulled from
`we309608566/mir2` through Git LFS. It is deliberately limited to observed formats;
it is not a claim that every Mir2 client revision uses identical variants.

## WIL header

| Offset | Size | Field | Observed value |
|---:|---:|---|---|
| 0 | 36 | Signature | `#ILIB v1.0-WEMADE Entertainment inc.` |
| 36–43 | 8 | Alignment / reserved | not interpreted |
| 44 | 4 | Image count | little-endian uint32 |
| 48 | 4 | Color count | 256 or 65536 in the sampled files |
| 52 | 4 | Palette byte count | 1024 in the sampled files; 768 is accepted for 8-bit RGB |
| 56 | variable | Palette / reserved palette area | precedes image records |

## WIX header and index

| Offset | Size | Field |
|---:|---:|---|
| 0 | 36 | `#INDX v1.0-WEMADE Entertainment inc.` |
| 36–43 | 8 | Alignment / reserved |
| 44 | 4 | Image count, little-endian uint32 |
| 48 | count × 4 | Little-endian uint32 WIL byte offsets |

The WIL and WIX image counts must match. Each WIX entry points directly to a WIL
record. Do **not** assume offsets are sorted: the sampled `ui1.wix` contains
out-of-order entries. Therefore record length must be calculated from its own
width, height, and pixel format, not from the next WIX offset.

## Frame record

At the WIL byte offset from WIX:

| Relative offset | Size | Field |
|---:|---:|---|
| 0 | 2 | signed little-endian width |
| 2 | 2 | signed little-endian height |
| 4 | 2 | signed little-endian HotX |
| 6 | 2 | signed little-endian HotY |
| 8 | width × height × bytes-per-pixel | pixel payload |

Small frames can have padding before the next record. Pixel payload length is
still derived from the dimensions and bit depth.

## Pixel formats observed

- **8-bit indexed:** WIL color count 256. Palette is 1024-byte RGBQUAD/BGRX or
  768-byte RGB. The decoder treats palette index 0 as transparent and ignores
  the fourth RGBQUAD byte (it is reserved, not a reliable alpha channel).
- **16-bit UI library:** `ui1.wil` reports color count 65536 and a 1024-byte
  reserved palette area. Its pixel payload is 16-bit little-endian RGB565.
  Pixel value 0 is treated as transparent. This interpretation was checked by
  decoding and visually inspecting UI frames; it remains an empirical variant
  until cross-checked against the original client source.

The decoder rejects the newer `WILI` marker and accepts the legacy `#ILIB`
signature only.

## Validation performed

The real client sample workflow compiles the same `wil_decoder.cpp` used by
Android and decodes the first, middle, and last indexed frames of every bundled
WIL/WIX pair. The bundle includes character, monster, hair, map, UI, effect,
weapon, and skill-related libraries. This smoke test checks dimensions and RGBA
byte lengths; it does not by itself prove action-table semantics, frame timing,
or multi-layer alignment.

## Observed Hum direction-block example

The first 64 raw frames in the pulled `Hum.wil` sample show a repeated pattern:
four visible frames followed by four 1×1 placeholder frames, repeated for eight
different facing directions. The visible sprite orientation changes at raw
indices 0, 8, 16, 24, 32, 40, 48, and 56. This is consistent with a measured
stride of `frameCount + skip = 4 + 4 = 8` for this particular opening action.

This confirms why a direction block cannot be calculated as simply
`start + direction * frameCount`. It does **not** establish that every Hum
action, monster, or skill uses the same frame count, skip, or delay. Those
values must come from the corresponding action metadata rather than being
copied to unrelated resources.
