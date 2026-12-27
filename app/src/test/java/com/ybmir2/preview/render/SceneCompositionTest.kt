package com.ybmir2.preview.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SceneCompositionTest {
    @Test fun sortsByExplicitPainterOrder() {
        val layers = listOf(
            SceneLayer("effect", "fx", 0f, 0f, 2f, 3f, 30),
            SceneLayer("ground", "ground", 0f, 0f, 0f, 0f, 10),
            SceneLayer("actor", "actor", 4f, 5f, 1f, 2f, 20)
        )
        assertEquals(listOf("ground", "actor", "effect"),
            SceneComposition.ordered(layers).map { it.id })
    }

    @Test fun preservesInsertionOrderForEqualPainterOrder() {
        val layers = listOf(
            SceneLayer("first", 1, 0f, 0f, 0f, 0f, 5),
            SceneLayer("second", 2, 0f, 0f, 0f, 0f, 5)
        )
        assertEquals(listOf("first", "second"),
            SceneComposition.ordered(layers).map { it.id })
    }

    @Test fun appliesHotspotExactlyOnceToLayerOrigin() {
        val layer = SceneLayer("actor", Unit, 100f, 80f, 12f, 24f, 1)
        assertEquals(88f, layer.left)
        assertEquals(56f, layer.top)
    }

    @Test fun rejectsInvalidAlphaAndNonFiniteCoordinates() {
        assertThrows(IllegalArgumentException::class.java) {
            SceneLayer("bad-alpha", Unit, 0f, 0f, 0f, 0f, 0, 1.1f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SceneLayer("bad-anchor", Unit, Float.NaN, 0f, 0f, 0f, 0)
        }
    }
}
