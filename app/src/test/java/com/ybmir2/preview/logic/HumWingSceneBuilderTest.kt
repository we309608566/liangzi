package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumWingSceneBuilderTest {
    private val base = HumActorSceneBuilder.Result(
        parts = listOf(
            HumActorSceneBuilder.Part(
                1, "WHumImg", 8, HumLayerComposition.Layer.BODY
            )
        ),
        missingLibraryKeys = emptySet()
    )

    private fun input(
        direction: Int = 3,
        effectFeature: Int = 2,
        currentFrame: Int = 20,
        wingFrame: Int = 5,
        isMainSelf: Boolean = false,
        hasFocusOrMagicTarget: Boolean = false,
        blend: Boolean = false,
        boFlag: Boolean = true
    ) = HumWingSceneBuilder.Input(
        effectFeature, direction, currentFrame, wingFrame, 90,
        isMainSelf, hasFocusOrMagicTarget, blend, boFlag
    )

    @Test fun directionsThreeToFivePlaceOrdinaryWingBeforeBaseParts() {
        val result = HumWingSceneBuilder.append(base, input(), mapOf("WHumWingImages" to 6))
        assertEquals(
            listOf(
                HumLayerComposition.Layer.WING_BEHIND_ACTOR,
                HumLayerComposition.Layer.BODY
            ),
            result.parts.map { it.layer }
        )
        assertEquals(600 + 3 * 8 + 5, result.parts.first().frameIndex)
    }

    @Test fun otherDirectionsPlaceOrdinaryWingAfterBaseParts() {
        val result = HumWingSceneBuilder.append(
            base, input(direction = 0), mapOf("WHumWingImages" to 6)
        )
        assertEquals(
            listOf(
                HumLayerComposition.Layer.BODY,
                HumLayerComposition.Layer.WING_FRONT_ACTOR
            ),
            result.parts.map { it.layer }
        )
    }

    @Test fun mainSelfRequiresBlendForOrdinaryWingRegardlessOfBoFlag() {
        val hidden = HumWingSceneBuilder.append(
            base, input(isMainSelf = true, blend = false, boFlag = true),
            mapOf("WHumWingImages" to 6)
        )
        assertEquals(1, hidden.parts.size)

        val visible = HumWingSceneBuilder.append(
            base, input(isMainSelf = true, blend = true, boFlag = false),
            mapOf("WHumWingImages" to 6)
        )
        assertEquals(2, visible.parts.size)
    }

    @Test fun nonSelfWorldPassUsesBoFlagEvenWithoutBlend() {
        val result = HumWingSceneBuilder.append(
            base, input(blend = false, boFlag = true), mapOf("WHumWingImages" to 6)
        )
        assertEquals(2, result.parts.size)
    }

    @Test fun behindPassFocusBranchRequiresBlendButFrontPassDoesNot() {
        val behindHidden = HumWingSceneBuilder.append(
            base,
            input(direction = 4, hasFocusOrMagicTarget = true, blend = false, boFlag = false),
            mapOf("WHumWingImages" to 6)
        )
        assertEquals(1, behindHidden.parts.size)

        val behindVisible = HumWingSceneBuilder.append(
            base,
            input(direction = 4, hasFocusOrMagicTarget = true, blend = true, boFlag = false),
            mapOf("WHumWingImages" to 6)
        )
        assertEquals(2, behindVisible.parts.size)

        val frontVisible = HumWingSceneBuilder.append(
            base,
            input(direction = 0, hasFocusOrMagicTarget = true, blend = false, boFlag = false),
            mapOf("WHumWingImages" to 6)
        )
        assertEquals(2, frontVisible.parts.size)
    }

    @Test fun featureFiftyIsAlwaysASeparatePostBaseSpecialOverlay() {
        val result = HumWingSceneBuilder.append(
            base,
            input(
                direction = 7, effectFeature = 50, currentFrame = 536, wingFrame = 19,
                isMainSelf = true, blend = false, boFlag = false
            ),
            mapOf("WEffectImg" to 7)
        )
        assertEquals(
            listOf(
                HumLayerComposition.Layer.BODY,
                HumLayerComposition.Layer.WING_SPECIAL_EFFECT_OVERLAY
            ),
            result.parts.map { it.layer }
        )
        assertEquals(371, result.parts.last().frameIndex)
    }

    @Test fun missingWingLibraryIsReportedWithoutRemovingBaseParts() {
        val result = HumWingSceneBuilder.append(base, input(), emptyMap())
        assertEquals(1, result.parts.size)
        assertTrue(result.missingLibraryKeys.contains("WHumWingImages"))
    }
}
