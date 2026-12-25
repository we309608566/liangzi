# wiltester

Standalone Mir2 WIX/WIL/PAL asset inspection and animation test application.

## Project boundary

This repository root is the complete wiltester project. The application is independent: it does not import, execute, or consume source code or build outputs from MaterialTester, MonoGame, or another game project.

In scope:
- WIX index inspection
- WIL sprite-frame decoding
- PAL palette loading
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

Desktop test assets are read from `./assets/`. Put only the WIX/WIL/PAL test files needed for the current inspection there; this directory is intentionally ignored by Git.

## Android resource location

The Android application is intended to read test assets from:

```
/storage/emulated/0/mir/Data/
```

The sibling `Map` and `Wav` directories are not read by this tool. Android storage permission and APK packaging are a separate implementation milestone; this initial commit is only the desktop application shell and does not claim to produce an APK.

## Format correctness

No binary layout, frame offset, palette rule, or animation sequence is guessed in this shell. WIX/WIL/PAL readers will be implemented against verified format evidence and covered by fixture-based tests before being connected to the renderer.
