package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumSpellEffectSceneBuilderTest {
    private val base = HumActorSceneBuilder.Result(
        parts = listOf(HumActorSceneBuilder.Part(
            libraryId = 1,
            libraryKey = "WHumImg",
            frameIndex = 10,
            layer = HumLayerComposition.Layer.BODY
        )),
        missingLibraryKeys = emptySet()
    )

    @Test fun appendsCastingSpriteToTheSceneWithResolvedLibraryAndFrame() {
        val scene = HumSpellEffectSceneBuilder.append(
            base = base,
            effectNumber = 9,
            currentEffectFrame = 2,
            worldX = null,
            worldY = null,
            libraryIds = mapOf("WMagic2Images" to 5)
        )
        assertEquals(HumLayerComposition.Layer.SPELL_CAST_EFFECT, scene.parts.last().layer)
        assertEquals("WMagic2Images", scene.parts.last().libraryKey)
        assertEquals(22, scene.parts.last().frameIndex)
        assertEquals(5, scene.parts.last().libraryId)
    }

    @Test fun missingOptionalEffectLibraryKeepsBaseActor() {
        val scene = HumSpellEffectSceneBuilder.append(
            base, 32, 0, null, null, emptyMap()
        )
        assertEquals(base.parts, scene.parts)
        assertTrue("WMon21Img" in scene.missingLibraryKeys)
    }

    @Test fun coordinateDependentDragonEffectDoesNotGuessMissingTiles() {
        val scene = HumSpellEffectSceneBuilder.append(
            base, 81, 0, null, null, mapOf("WDragonImg" to 10)
        )
        assertEquals(base, scene)
    }
}
