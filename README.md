# wiltester

Standalone Mir2 WIX/WIL/PAL asset inspection and animation test application.

## Project boundary

This repository root is the complete wiltester project. The application is independent: it does not import, execute, or consume source code or build outputs from MaterialTester, MonoGame, or another game project.

In scope:
- WIX index inspection
- WIL sprite-frame decoding
- embedded WIL RGBQUAD palette expansion
- multi-layer animation composition and playback
- playback speed, loop/once mode, and reset
- diagnostic logging

Out of scope:
- maps, networking, combat, login, NPCs, protocols, servers, and game saves

## Technology

- Go 1.22+
- Ebitengine v2.8.0

## Run on desktop

```sh
go mod tidy
go run .
```

The desktop preview scans `./assets/` for the first paired `.wil` and `.wix` files. The directory is intentionally ignored by Git.

## Android resource location

The Android application scans:

```
/storage/emulated/0/mir/Data/
```

The sibling `Map` and `Wav` directories are not read. Android storage permission handling and APK packaging remain separate milestones; the current preview implementation does not claim to produce an APK.

## Verified format behavior

- WIL and WIX header layouts are selected using the original Delphi `VerFlag == 0` legacy rule.
- WIL embedded palette entries are read as 256 four-byte RGBQUAD values (B, G, R, reserved).
- WIX entries are signed 32-bit file offsets.
- Indexed sprite pixels are expanded through the embedded palette; palette index zero is transparent.
- Frame row stride can be specified explicitly. The packed `width * height` path matches the original Delphi `LoadAllData` read length. The DirectDraw row-padded path remains caller-selectable and must be verified against real assets before becoming a default.

Standalone `.pal` file parsing is not implemented because its format has not yet been verified from the authoritative Delphi source.
