# Hum layer composition and resource lookup: Delphi source findings

Reference source is pinned to:

- Repository: https://github.com/lzxsz/MIR2
- Commit: `98711dad31567d9a7e272956f6c5a2487000848`
- Files: `GameOfMir/MirClient/Actor.pas`, `GameOfMir/MirClient/ClMain.pas`

## Confirmed base draw order

1. `THumActor.LoadSurface` loads the body via `GetWHumImg(m_btDress, m_btSex, m_nCurrentFrame, ...)`, hair via `g_WHairImgImages.GetCachedImage(m_nHairOffset + m_nCurrentFrame, ...)`, and weapon via `GetWWeaponImg(m_btWeapon, m_btSex, m_nCurrentFrame, ...)`. These are separate image sources, all keyed by the current animation frame.
2. `THumActor.DrawChr` reads `WORDER[m_btSex, m_nCurrentFrame]` into `m_nWpord` for frames 0..599.
3. When `m_nWpord = 0`, the weapon is drawn before the body and hair.
4. The body is drawn next, followed by hair.
5. When `m_nWpord = 1`, the weapon is drawn after body and hair.
6. The weapon is only drawn when `m_btWeapon >= 2`, its surface exists, and `m_boHideWeapon` is false. The weapon glimmer routine follows the weapon draw.

## Confirmed resource lookup rules

From `ClMain.pas`:

- `GetWHumImg`: `FileIdx = (Dress - sex) div 2`. If `FileIdx < 50`, use built-in `g_WHumImgImages` at `600 * Dress + frame`. Otherwise load `Graphics/Human/{FileIdx}.wil` and use `600 * sex + frame`.
- `GetWWeaponImg`: `FileIdx = (Weapon - sex) div 2`. If `FileIdx < 100`, use built-in `g_WWeaponImages` at `600 * Weapon + frame`. Otherwise load `Graphics/Weapon/{FileIdx}.wil` and use `600 * sex + frame`.
- Hair uses the shared `g_WHairImgImages` library. The feature value is clamped against `ImageCount div 600 div 2`, doubled, then converted to offset `600 * (hairVariant + sex)`. A resulting variant value <= 1 disables the hair layer.

Relevant source ranges:

- Actor.pas feature offsets: lines 3176-3198
- Actor.pas LoadSurface: lines 3716-3766
- Actor.pas WORDER selection and base draw ordering: lines 3786-3852
- ClMain.pas GetWWeaponImg: lines 6869-6903
- ClMain.pas GetWHumImg: lines 6905-6939
- Effect overlays: Actor.pas lines 3856-3959

## Implementation boundary

`HumLayerComposition` models only the confirmed base body-part ordering. `HumResourceLookup` models the confirmed body, hair and weapon resource/frame lookup arithmetic.

The complete WORDER[sex][frame] table (two 600-byte rows) is now copied from this exact Actor.pas declaration into WorderTable.kt. HumLayerComposition.resolveForFrame reads the table for the current sex and frame. Out-of-range sex/frame values return unknown and suppress weapon drawing rather than inventing an order. Wing, magic, hit, shield and weapon-break effects have separate conditions and drawing paths. They remain separate layers until their source conditions and timing are modeled independently. Sprite anchor offsets must be read from each decoded WIL frame's px/py metadata.


## Renderer ordering constraint

The native scene command keeps visual offsets (offsetX, offsetY) separate from the scene sort key (sortY). Ordinary world-scene commands sort by world Y. Hum body-part commands for one actor share the actor's sort key, so stable insertion order preserves the WORDER sequence even when the body, hair, and weapon have different visual offsets. Component depth order is not the same thing as world-Y sorting.
