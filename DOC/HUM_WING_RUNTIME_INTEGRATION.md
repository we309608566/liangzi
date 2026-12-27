# Hum wing preview runtime integration

The preview now owns a lifecycle-scoped `HumWingPreviewRuntime`. It is seeded
when the Hum actor preview is opened, using the same monotonic millisecond
clock domain as the Choreographer frame callback. Changing action groups does
not reset the wing tick origin, matching Delphi's shared `m_dwFrameTick`.

The Hum-only wing row exposes explicit preview inputs:
- effect feature 0, 1, 2, or 50;
- main-self call role;
- `blend`, `boFlag`, and global focus/magic-target presence.

These are diagnostic inputs, not inferred live game state. The scene path is
base body/weapon/hair -> direction-aware wing pass -> existing hit/weapon-break
overlays. Wing animation is advanced by the render/update loop using the
selected action's frame time. Ordinary wings animate only while actor frame is
below 64; feature 50 only while actor frame is at most 536.

This integrates the preview's clock and composition path. It does not claim
that the tool has a live game actor, server-driven feature state, or real
DrawChr call arguments. Those must be supplied by an actual game runtime.
