# Hum spell-cast effect mapping

This mapping follows the pinned Delphi client source:

- `Actor.pas`: `THumActor.CalcActorFrame` initializes
  `m_nCurEffFrame`, sets `m_boUseMagic`, and chooses `m_nSpellFrame`.
- `Actor.pas`: `THumActor.DrawChr` calls
  `GetEffectBase(EffectNumber - 1, 0)`, adds `m_nCurEffFrame`, and draws the
  returned image at the actor origin using the decoded sprite offsets.
- `magiceff.pas`: `GetEffectBase` selects Magic, Magic2, Mon21, Mon22, or
  Dragon image libraries and provides the EffectBase table.
- `Share.pas`: the shared files are `Data/Magic.wil`, `Data/Magic2.wil`,
  `Data/Mon%d.wil`, and `Data/Dragon.wil`.

Spell frame count defaults to `DEFSPELLFRAME = 10`; effect numbers 22 and 43
use 10 and 20 frames respectively, number 26 uses 20, and number 35 uses 15.
Dragon effects 81 and 82 choose their base frame from the actor's world tile.
The resolver requires those coordinates and returns no frame if they are absent.

The scene builder appends the casting sprite after the bubble-shield pass and
before hit/weapon-break overlays, matching the order in `DrawChr`. This commit
adds the source-backed resolver and scene-building foundation; it does not yet
simulate the server acknowledgement wait in `THumActor.Run` or activate a
live spell action in the preview UI.
