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

## Desktop
```sh
go mod tidy
go run .
```
The preview scans `./assets/` for the first paired `.wil` and `.wix` files.

## Android resources
The Android application scans `/storage/emulated/0/mir/Data/`. The sibling `Map` and `Wav` directories are not read. Android storage permission and APK packaging are pending milestones.

## Format notes
- WIL/WIX layout selection follows Delphi `VerFlag == 0`.
- Embedded palette is 256 RGBQUAD entries (B, G, R, reserved).
- WIX entries are signed 32-bit file offsets.
- Palette index zero is transparent.
- Preview playback currently uses a configurable-in-code 100 ms/frame timing placeholder. This is not claimed to be the original per-animation timing.
- Standalone `.pal` parsing remains unimplemented because its format is not verified from authoritative Delphi source.
