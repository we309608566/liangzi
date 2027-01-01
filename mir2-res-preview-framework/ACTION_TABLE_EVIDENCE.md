# Hum action table evidence

## Source priority

1. Anniversary Android port: we309608566/mir2
   - android/app/src/main/java/com/mir2/android/MirMapRenderer.kt
     commit ccee27707a699b9076df0f1fcd276911420acd0f
   - android/app/src/main/java/com/mir2/android/VirtualJoystick.kt
     commit 06297bdd29d12c27d25927839ec40348b7d47687
2. Original Delphi client: lzxsz/MIR2
   - GameOfMir/MirClient/Actor.pas
   - pinned commit 98711dad31567d9a7e272956f6c5a2487000848

The Android port is authoritative when it defines an action. The original Delphi table fills actions not implemented by the Android port; those entries remain visibly tagged as original-baseline values.

## Port-verified actions

| Action | start | frame | skip | ftime ms | Source |
|---|---:|---:|---:|---:|---|
| Stand | 0 | 4 | 4 | 200 | Android port |
| Walk | 64 | 6 | 2 | 120 | Android port |
| Run | 64 | 6 | 2 | 72 | Android port |

The Android port uses a Hum base index of 1200 and an 8-slot direction stride. skip = 8 - frame for these three actions. Animation advancement uses elapsed action time; Choreographer/Swappy only schedule and pace presentation.

This intentionally differs from the original Delphi table for Walk and Run. The port values win:
- Delphi Walk: start=64, frame=6, skip=2, ftime=90.
- Delphi Run: start=128, frame=6, skip=2, ftime=120.
- Android port Run uses start=64, ftime=72; this is the value used by the preview.

## Original Delphi baseline actions not implemented in the Android port

| Action | start | frame | skip | ftime ms | useTick |
|---|---:|---:|---:|---:|---:|
| RushLeft | 128 | 3 | 5 | 120 | 3 |
| RushRight | 131 | 3 | 5 | 120 | 3 |
| WarMode | 192 | 1 | 0 | 200 | 0 |
| Hit | 200 | 6 | 2 | 85 | 0 |
| HeavyHit | 264 | 6 | 2 | 90 | 0 |
| BigHit | 328 | 8 | 0 | 70 | 0 |
| Spell | 392 | 6 | 2 | 60 | 0 |
| Sitdown | 456 | 2 | 0 | 300 | 0 |
| Struck | 472 | 3 | 5 | 70 | 0 |
| Die | 536 | 4 | 4 | 120 | 0 |

These entries are labeled 原版基线 in the action selector. They are not described as verified by the anniversary Android port.

ActFireHitReady is present in the Delphi HA record (start=192, frame=6, skip=4, ftime=70), but its SM_READYFIREHIT execution branch is commented out in the pinned source. It is therefore not exposed as a playable preview action.

## Client/server simulation boundary

GameScheduler sends only SELECT_ENTITY(row) and PLAY_ACTION(action) business commands. It never sends a WIL index, frame number, frame timing, direction stride, or decoded bitmap. MirActionResolver on the client resolves those local values from the source-ranked action table.

## Not yet verified

- Monster action tables and the Race / RaceImg / appearance-to-library mapping are not filled from assumptions.
- Weapon/equipment layers and their per-frame ordering require source evidence from the higher-priority Android port or the pinned Delphi source.
- The 16-bit WIL decoder remains disabled pending a real 16-bit asset sample.
