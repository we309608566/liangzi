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
        casterDisplacementX: Int = 0,
        casterDisplacementY: Int = 0
    ): List<MagicDrawCmd> = snapshot.nodes.mapNotNull { node ->
        if (node.fireNumber !in 1..6) return@mapNotNull null
        MagicDrawCmd(
            assetKey = assetKey,
            spriteIndex = effectBase + node.fireNumber - 1,
            // Keep node coordinates caster-relative here. HumActorSceneRenderer
            // applies the shared half-cell anchor once; native rendering applies WIL hotX/hotY.
            drawX = node.x - casterDisplacementX,
            drawY = node.y - casterDisplacementY,
            layer = layer
        )
    }
}
