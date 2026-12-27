# Hum spell-cast runtime

This runtime models the Delphi actor-attached cast overlay and the source-defined
handoff point to the separate server-driven Magic entity system.

## Source-clock state machine

The source-clock API is beginCast(..., nowMs, isMainSelf),
onServerMagicResult(code, nowMs), and onActorTick(nowMs).

- The actor's wait-request timestamp is seeded when casting begins.
- Actor frame advancement uses a strict elapsed-time greater-than comparison.
- The local player uses the configured actor frame interval. Other actors use
  Delphi's Round(frameTime / 1.8) interval.
- The server wait gate occurs when the attached effect cursor is
  spellFrameCount - 2.
- At that gate, a negative server code keeps the actor waiting. A non-negative
  code allows the next actor/effect frame to advance.
- MagicTimeOut is strict greater-than: 3000ms for the local player and 2000ms
  for other actors. Timeout clears the server code and permits advancement.
- The one-shot launch event occurs only after advancement reaches
  spellFrameCount - 1 and the server code is positive. The code is cleared
  after dispatch.

## Actor action end and overlay lifecycle

The actor frame cursor may advance onto the inclusive actorEndFrame. On the
next eligible actor-clock tick, the runtime ends the cast action, clears its
active state, and emits actorActionEnded. MainActivity handles that event by
disabling the Hum attached overlay, pausing the preview player, and restoring
the cast controls. The overlay therefore does not remain frozen on its final
frame after the actor action has ended.

This follows the Delphi actor lifecycle: when the action reaches its end frame,
the next eligible Run tick resets the current action and clears m_boUseMagic.
The attached overlay is only drawn while m_boUseMagic is true and its effect
cursor remains within the configured spell-frame range.

## Preview diagnostic API

onEffectFrameAdvanced() and the one-argument onServerMagicResult(code) remain
available for manual preview controls. They are intentionally simpler
diagnostic inputs and do not claim to reproduce the timed actor wait.

## Boundary

The launch event returns the server Magic code to a separate runtime. The
caller must route it to a PlayScene.NewMagic-style projectile/explosion
system. It must not append that entity to the Hum attached-overlay layer.
This component does not yet implement the complete Magic entity renderer,
network transport, or all surrounding actor action-state transitions.
