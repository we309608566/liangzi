# Hum wing scene passes

Source: `lzxsz/MIR2` fixed commit
`98711dad31567d9a7e272956f6c5a2487000848`.

The exact source paths are `GameOfMir/Client/Actor.pas` and
`GameOfMir/Client/PlayScn.pas` (the pinned repository does not use a
`GameOfMir/MirClient` directory).

## DrawChr call sites

`PlayScn.pas` invokes ordinary actors from the map-row pass with
`DrawChr(..., FALSE, TRUE)`. It later draws the main character, focus
creature, and magic target with `DrawChr(..., TRUE, FALSE)`. These are
distinct call roles; the source does not establish that every actor is
called twice. The Android builder therefore takes `blend` and `boFlag`
as explicit call inputs rather than fabricating a universal two-pass actor
render.

## Ordinary wing pass

In `THumActor.DrawChr`, effect features other than 50 use the early wing
branch for directions 3, 4, and 5, before weapon/body/hair. For directions
0, 1, 2, 6, and 7, the ordinary wing branch occurs after the base parts.
The branch conditions differ:

- Main-self draws an ordinary wing only when `blend` is true; the two
  `boFlag` branches both draw in that case.
- For directions 3..5, a non-self actor draws when `boFlag` is true, or
  when the global focus/magic-target condition is true, `blend` is true,
  and `boFlag` is false.
- For directions 0, 1, 2, 6, and 7, a non-self actor draws when
  `boFlag` is true, or when the global focus/magic-target condition is
  true and `boFlag` is false. This later branch does not additionally
  test `blend`.

The global focus/magic-target flag is passed explicitly because the Delphi
condition checks whether either global target pointer exists, not whether
the current actor equals that target.

## Feature 50

Feature 50 uses `WEffectImg` and is drawn after the base weapon/body/hair
parts as a blended special overlay. This branch is not gated by the ordinary
wing `blend`/`boFlag` conditions. Its frame/tick rules remain in
`HumWingAnimationClock` and `HumWingFrameResolver`; the scene builder
only places the supplied active frame.

## Android implementation boundary

`HumWingSceneBuilder` now preserves the source draw order and the
call-specific visibility conditions. It reports a missing wing library
without suppressing the base actor. It is a pure composition helper and is
not yet wired to actor lifecycle/runtime state in `MainActivity`.
The caller must provide the actual effect feature, wing frame, actor role,
global target-presence condition, and the exact `blend`/`boFlag` values.
No effect activation or `m_bo2D0` rendering meaning is inferred here.
