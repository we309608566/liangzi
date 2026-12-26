# Hum layer composition: Delphi source findings

Reference source is pinned to:

- Repository: https://github.com/lzxsz/MIR2
- Commit: `98711dad31567d9a7e272956f6c5a2487000848`
- File: `GameOfMir/MirClient/Actor.pas`

## Confirmed by source

1. `THumActor.LoadSurface` loads the body via `GetWHumImg(m_btDress, m_btSex, m_nCurrentFrame, ...)`, hair via `g_WHairImgImages.GetCachedImage(m_nHairOffset + m_nCurrentFrame, ...)`, and weapon via `GetWWeaponImg(m_btWeapon, m_btSex, m_nCurrentFrame, ...)`. These are separate image sources, all keyed by the current animation frame.
2. `THumActor.DrawChr` reads `WORDER[m_btSex, m_nCurrentFrame]` into `m_nWpord` for frames 0..599.
3. When `m_nWpord = 0`, the weapon is drawn before the body and hair.
4. The body is drawn next, followed by hair.
5. When `m_nWpord = 1`, the weapon is drawn after body and hair.
6. The weapon is only drawn when `m_btWeapon >= 2`, its surface exists, and `m_boHideWeapon` is false. The weapon glimmer routine follows the weapon draw.

Relevant source ranges:

- LoadSurface: Actor.pas lines 3716-3766
- WORDER selection and base draw ordering: Actor.pas lines 3786-3852
- Effect overlays: Actor.pas lines 3856-3959

## Implementation boundary

`HumLayerComposition` models only the confirmed base body-part ordering. The exact WORDER table values must be imported from their source definition; they are not guessed here.

Wing, magic, hit, shield and weapon-break effects have separate conditions and drawing paths. They remain separate layers until their source conditions and timing are modeled independently. Sprite frame indices and per-part anchor offsets must come from the actual asset lookup/configuration, not from assumptions.
