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
    ): List<MagicDrawCmd> {
        val commands = mutableListOf<MagicDrawCmd>()
        var previousDrawKey: Triple<Int, Int, Int>? = null
        snapshot.nodes.forEach { node ->
            if (node.fireNumber !in 1..6) return@forEach
            val spriteIndex = effectBase + node.fireNumber - 1
            val drawX = node.x - casterDisplacementX
            val drawY = node.y - casterDisplacementY
            // Safe subset of Delphi's prx/pry suppression: identical frame + node
            // position guarantees identical WIL hot offsets. Cross-frame
            // final-position dedupe requires resolved WIL hotX/hotY values.
            val drawKey = Triple(drawX, drawY, spriteIndex)
            if (drawKey != previousDrawKey) {
                commands += MagicDrawCmd(
                    assetKey = assetKey,
                    spriteIndex = spriteIndex,
                    drawX = drawX,
                    drawY = drawY,
                    layer = layer
                )
                previousDrawKey = drawKey
            }
        }
        return commands
    }
}
