# Hum bubble-defence preview runtime

The bubble-defence overlay is source-backed by Delphi `Actor.pas`:

- State bit `STATE_BUBBLEDEFENCEUP` gates drawing.
- The active overlay uses `Data/Magic.wil` (`WMagicImages`).
- During `SM_STRUCK`, while the struck counter is below 3, frames are
  `3900 + counter`; otherwise the general loop is `3890 + (count mod 3)`.
- The shared actor Run clock advances only when elapsed time is strictly
  greater than 120 ms. It increments both the general animation counter and
  struck counter; the general counter wraps after 100000.
- Entering the struck action resets the struck counter and shared tick origin,
  but does not reset the general animation counter.

The Hum-only diagnostic checkbox explicitly simulates the state bit and is off
by default. The existing hit-effect diagnostic button also reports entry and
exit of the struck action to the bubble runtime. The scene pass is ordered:
base body/weapon/hair -> wing pass -> bubble shield -> hit/weapon-break overlays.

The optional Magic library is never required for base Hum rendering. If it is
missing, the actor remains visible and the scene reports the missing key.

This is a preview diagnostic, not a live server/game-state integration. The
general counter is advanced by the preview's active Choreographer update loop;
when no preview update loop is running, no actor Run ticks are simulated.
