package com.ybmir2.preview.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SpriteLayerGeometryTest {
    @Test fun layersShareHotspotAnchorAndExpandCanvasBounds() {
        val layout = SpriteLayerGeometry.layout(
            listOf(
                SpriteLayerMetrics(2, 20, 30, 5, 8),
                SpriteLayerMetrics(0, 12, 16, 3, 4),
                SpriteLayerMetrics(1, 8, 10, 2, 6)
            )
        )

        assertEquals(SpriteCanvasBounds(-5, -8, 15, 22), layout.bounds)
        assertEquals(listOf(0, 1, 2), layout.placements.map { it.layerOrdinal })
        assertEquals(SpriteLayerPlacement(0, -3, -4, 9, 12), layout.placements[0])
        assertEquals(SpriteLayerPlacement(2, -5, -8, 15, 22), layout.placements[2])
    }

    @Test fun duplicateLayerOrdinalsKeepEverySpritePlacementInStableOrder() {
        val layout = SpriteLayerGeometry.layout(
            listOf(
                SpriteLayerMetrics(1, 10, 12, 2, 3),
                SpriteLayerMetrics(1, 20, 24, 4, 6),
                SpriteLayerMetrics(2, 8, 9, 1, 2)
            )
        )
        assertEquals(listOf(1, 1, 2), layout.placements.map { it.layerOrdinal })
        assertEquals(SpriteLayerPlacement(1, -2, -3, 8, 9), layout.placements[0])
        assertEquals(SpriteLayerPlacement(1, -4, -6, 16, 18), layout.placements[1])
        assertEquals(SpriteLayerPlacement(2, -1, -2, 7, 7), layout.placements[2])
    }

    @Test fun oneLayerUsesItsOwnHotspotAsCanvasOrigin() {
        val layout = SpriteLayerGeometry.layout(
            listOf(SpriteLayerMetrics(7, 40, 24, 11, 9))
        )
        assertEquals(SpriteCanvasBounds(-11, -9, 29, 15), layout.bounds)
        assertEquals(40, layout.bounds.width)
        assertEquals(24, layout.bounds.height)
    }
}
