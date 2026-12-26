# ybmir2-preview v0.1.1

Follow-up preview build with the Delphi-source-corrected WIL/WIX parser and native
five-group GLES texture window.

## Included

- Correct Delphi legacy/current WIL/WIX header layouts:
  - Legacy: WIL palette at byte 56, WIX offsets at byte 48, 8-byte image records.
  - Current: WIL palette at byte 60, WIX offsets at byte 52, 12-byte image records.
- Delphi Pascal `String[40]` title recognition alongside the branch's literal magic titles.
- Separate anniversary `#ILIB/#INDX` parsing: 56-byte WIL / 48-byte WIX headers, version flag at WIL +40, and 8/12-byte records.
- Delphi 8-bit indexed pixels and anniversary 8-bit/RGB565 pixels, DWORD-aligned rows,
  palette index zero transparency, bottom-up row handling.
- Sprite offsets applied as Delphi does: base draw coordinate plus `px/py`.
- Native host fixtures for Delphi legacy/current and anniversary indexed-8/RGB565 layouts,
  plus explicit WILI rejection.
- GLES texture preload/release connected to the center group and two groups on either side.
- Group-window textures use reference-counted pins, including overlapping frame ranges; failed partial group preloads are rolled back.
- Cache window rebuild after EGL context recreation.
- Frame stepping, speed controls, loop and auto-next behavior.

## Known limitations

- `WILI` files are detected but not decoded; their header and paired index layout still need
  structural verification against the actual ten-year resource files.
- Magic.ini / Monster.ini semantic group discovery is not connected. The currently exposed
  Hum, listed monster and Prguse ranges remain the explicitly approved OriginalAnimConfig.
- The canvas currently displays one sprite at a time. Full multi-layer scene composition,
  Y-sort and multi-sprite scene objects remain future work.
- CI success is not physical-device acceptance. Verify the APK on the target Android phone.
- Release APK uses the generated Android debug signing identity for preview installation,
  not a production signing key. Each CI run may generate a different debug key; uninstall an
  earlier preview APK first if Android rejects an in-place update due to signature mismatch.
