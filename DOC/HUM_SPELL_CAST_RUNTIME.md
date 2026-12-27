# Hum spell-cast runtime boundary

This runtime models only the Delphi actor-attached cast overlay and its
source-defined handoff point to a separate server-driven Magic entity system.

- `beginCast(effectNumber)` uses the effect-specific frame count already
  extracted from `THumActor.CalcActorFrame`.
- `onEffectFrameAdvanced()` is an explicit actor-event input. The runtime
  does not invent a timer or assume a fixed FPS.
- `onServerMagicResult(code)` records the asynchronous server result.
- A one-shot `launchMagicCode` event is returned only when the attached
  effect cursor is `spellFrameCount - 1` and a positive server code exists.
  The code is cleared after dispatch, matching the Delphi handoff.
- The caller must route `launchMagicCode` to a separate projectile/explosion
  runtime. It must not append that entity to the Hum attached-overlay layer.
- `finishCast()` clears the attached cast state when the actor exits casting.

This is an event-driven logic component and unit-tested boundary, not a claim
that the preview UI is already connected to live server events or that the
complete Delphi cast wait/timeout state machine has been reproduced.
