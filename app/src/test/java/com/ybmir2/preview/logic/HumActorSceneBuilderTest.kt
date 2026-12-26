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

    @Test fun weaponBreakUsesDelphiBaseDirectionStrideAnd120msClock() {
        val first = HumEffectFrameResolver.weaponBreak(direction = 0, currentEffectFrame = 0)
        val lastDirection = HumEffectFrameResolver.weaponBreak(direction = 7, currentEffectFrame = 4)
        assertEquals("WMagicImages", first?.libraryKey)
        assertEquals(3750, first?.frameIndex)
        assertEquals(HumEffectFrameResolver.FrameClock.INDEPENDENT, first?.frameClock)
        assertEquals(120, first?.frameTimeMs)
        assertEquals(3824, lastDirection?.frameIndex)
        assertTrue(HumEffectFrameResolver.weaponBreak(8, 0) == null)
        assertTrue(HumEffectFrameResolver.weaponBreak(0, 5) == null)
    }

    @Test fun hitEffectUsesDelphiHitBasesAndActorActionClock() {
        val first = HumEffectFrameResolver.hit(1, 0, 0)
        val fifthDirectionFrame = HumEffectFrameResolver.hit(5, 7, 9)
        val sixthEffect = HumEffectFrameResolver.hit(6, 2, 3)
        assertEquals(800, first?.frameIndex)
        assertEquals(HumEffectFrameResolver.FrameClock.ACTOR_ACTION, first?.frameClock)
        assertEquals(null, first?.frameTimeMs)
        assertEquals(3390 + 70 + 9, fifthDirectionFrame?.frameIndex)
        assertEquals("WMagic2Images", sixthEffect?.libraryKey)
        assertEquals(23, sixthEffect?.frameIndex)
        assertTrue(HumEffectFrameResolver.hit(8, 0, 0) == null)
        assertTrue(HumEffectFrameResolver.hit(1, 0, 10) == null)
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
