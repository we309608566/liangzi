# Animation group configuration

The optional file is `Data/preview_config/anim_group.csv`. Its columns are:

`name,type,wilName,startRawIndex,frameCount,loop,blendMode,comment,frameDelayMs,skip,directionCount`

The first eight columns retain the existing catalog format. The final three are
required together before the Android previewer will play a configured group:

- `frameDelayMs`: measured milliseconds per displayed frame (1–10000).
- `skip`: raw WIL entries skipped between direction blocks (0 or greater).
- `directionCount`: number of direction blocks (1–16).

If any of these three values is absent, the row remains visible in the list but
is not auto-played. The previewer does not guess a frame delay or assume that
every actor has one direction.

Supported blend names are `normal` / `alpha` and `add` / `additive`.
For a directional action, the raw index is calculated as:

`startRawIndex + direction * (frameCount + skip) + animationFrame`

This formula is covered by `MirActionPlayerTest`. The Hum client sample's
opening 64 raw frames empirically show four visible frames followed by four
placeholder frames in each of eight direction blocks. That example supports
the stride formula, but does not provide the correct timing for that action.
Obtain timing and each action's actual frame/skip counts from validated client
metadata before adding a playable row.
