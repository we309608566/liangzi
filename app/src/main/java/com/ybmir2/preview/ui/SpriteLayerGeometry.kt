package com.ybmir2.preview.ui

/** Geometry shared by every sprite in one composed frame. */
data class SpriteLayerMetrics(
    val layerOrdinal: Int,
    val width: Int,
    val height: Int,
    val hotX: Int,
    val hotY: Int
) {
    init {
        require(width > 0 && height > 0)
    }
}

data class SpriteLayerPlacement(
    val layerOrdinal: Int,
    /** Sprite rectangle relative to the shared anchor, in source pixels. */
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)

data class SpriteCanvasBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Calculates all sprite rectangles against one shared origin. The WIL hotspot
 * is the anchor: sprite top-left is (-hotX, -hotY). Layer order is ascending.
 */
object SpriteLayerGeometry {
    data class Layout(
        val bounds: SpriteCanvasBounds,
        val placements: List<SpriteLayerPlacement>
    )

    fun layout(layers: List<SpriteLayerMetrics>): Layout {
        require(layers.isNotEmpty()) { "at least one sprite layer is required" }
        val placements = layers.map { layer ->
            SpriteLayerPlacement(
                layer.layerOrdinal,
                -layer.hotX,
                -layer.hotY,
                layer.width - layer.hotX,
                layer.height - layer.hotY
            )
        }.sortedWith(compareBy<SpriteLayerPlacement> { it.layerOrdinal })
        val bounds = SpriteCanvasBounds(
            placements.minOf { it.left },
            placements.minOf { it.top },
            placements.maxOf { it.right },
            placements.maxOf { it.bottom }
        )
        require(bounds.width > 0 && bounds.height > 0)
        return Layout(bounds, placements)
    }
}
