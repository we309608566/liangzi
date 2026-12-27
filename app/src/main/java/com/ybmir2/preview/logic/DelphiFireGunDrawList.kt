package com.ybmir2.preview.logic

/**
 * Converts Delphi fire-gun trail slots to the existing native Magic draw-command format.
 * Image-library anchor offsets are still resolved by the native sprite renderer;
 * this mapper preserves the per-node world coordinates and Delphi frame selection.
 */
object DelphiFireGunDrawList {
    fun build(
        snapshot: DelphiFireGunTrailSnapshot,
        assetKey: String = "Magic",
        effectBase: Int = 930,
        layer: Int = 0,
        cameraShiftX: Int = 0,
        cameraShiftY: Int = 0
    ): List<MagicDrawCmd> = snapshot.nodes.mapNotNull { node ->
        if (node.fireNumber !in 1..6) return@mapNotNull null
        MagicDrawCmd(
            assetKey = assetKey,
            spriteIndex = effectBase + node.fireNumber - 1,
            // Delphi DrawEff subtracts half a map cell and the caster-relative camera shift.
            // WIL hotX/hotY are applied later by the native renderer.
            drawX = node.x - 24 - cameraShiftX,
            drawY = node.y - 16 - cameraShiftY,
            layer = layer
        )
    }
}
