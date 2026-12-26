package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumActorSceneBuilderTest {
    @Test fun buildsBodyHairAndWeaponInDelphiWorderOrder() {
        val result = HumActorSceneBuilder.build(
            HumActorSceneBuilder.Actor(
                dress = 0, sex = 0, currentFrame = 8, weapon = 2,
                hairFeature = 2, hairImageCount = 3600
            ),
            mapOf("WHumImg" to 0, "WHairImg" to 2, "WWeapon" to 3)
        )
        assertTrue(result.missingLibraryKeys.isEmpty())
        assertEquals(
            listOf(
                HumLayerComposition.Layer.BODY,
                HumLayerComposition.Layer.HAIR,
                HumLayerComposition.Layer.FRONT_WEAPON
            ),
            result.parts.map { it.layer }
        )
        assertEquals(listOf(8, 2408, 1208), result.parts.map { it.frameIndex })
        assertEquals(listOf(0, 2, 3), result.parts.map { it.libraryId })
    }

    @Test fun reportsMissingLibraryInsteadOfRedirectingToHum() {
        val result = HumActorSceneBuilder.build(
            HumActorSceneBuilder.Actor(
                dress = 0, sex = 0, currentFrame = 0, weapon = 0,
                hairFeature = 0, hairImageCount = 3600
            ),
            emptyMap()
        )
        assertTrue(result.parts.isEmpty())
        assertEquals(setOf("WHumImg"), result.missingLibraryKeys)
    }

    @Test fun missingOptionalHairDoesNotSuppressBodyRendering() {
        val result = HumActorSceneBuilder.build(
            HumActorSceneBuilder.Actor(
                dress = 0, sex = 0, currentFrame = 8, weapon = 0,
                hairFeature = 2, hairImageCount = 3600
            ),
            mapOf("WHumImg" to 1)
        )
        assertEquals(listOf(HumLayerComposition.Layer.BODY), result.parts.map { it.layer })
        assertEquals(setOf("WHairImg"), result.missingLibraryKeys)
        assertTrue(HumActorSceneRenderer.canRender(result))
    }

    @Test fun missingBodyCannotBeHiddenByAnAvailableOptionalPart() {
        val result = HumActorSceneBuilder.build(
            HumActorSceneBuilder.Actor(
                dress = 0, sex = 0, currentFrame = 8, weapon = 0,
                hairFeature = 2, hairImageCount = 3600
            ),
            mapOf("WHairImg" to 2)
        )
        assertEquals(listOf(HumLayerComposition.Layer.HAIR), result.parts.map { it.layer })
        assertEquals(setOf("WHumImg"), result.missingLibraryKeys)
        assertTrue(!HumActorSceneRenderer.canRender(result))
    }

    @Test fun hiddenWeaponIsNotEmitted() {
        val result = HumActorSceneBuilder.build(
            HumActorSceneBuilder.Actor(
                dress = 0, sex = 0, currentFrame = 8, weapon = 2,
                hairFeature = 0, hairImageCount = 3600, weaponHidden = true
            ),
            mapOf("WHumImg" to 0, "WWeapon" to 3)
        )
        assertEquals(listOf(HumLayerComposition.Layer.BODY), result.parts.map { it.layer })
    }
}
