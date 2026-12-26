package com.ybmir2.preview.logic

import org.junit.Assert.*
import org.junit.Test

class HumActorEffectSceneBuilderTest {
    private fun baseScene() = HumActorSceneBuilder.Result(
        parts = listOf(
            HumActorSceneBuilder.Part(
                libraryId = 1,
                libraryKey = "WHumImg",
                frameIndex = 208,
                layer = HumLayerComposition.Layer.BODY
            )
        ),
        missingLibraryKeys = emptySet()
    )

    @Test fun appendsHitThenWeaponBreakAfterBaseActorParts() {
        val result = HumActorEffectSceneBuilder.append(
            base = baseScene(),
            input = HumActorEffectSceneBuilder.Input(
                direction = 2,
                hitAction = HumActorEffectSceneBuilder.HitAction.POWER_HIT,
                actionFrameOffset = 3,
                weaponBreakFrame = 4
            ),
            libraryIds = mapOf("WMagicImages" to 4, "WMagic2Images" to 5)
        )

        assertEquals(
            listOf(
                HumLayerComposition.Layer.BODY,
                HumLayerComposition.Layer.HIT_EFFECT,
                HumLayerComposition.Layer.WEAPON_BREAK_EFFECT
            ),
            result.parts.map { it.layer }
        )
        assertEquals(listOf(208, 823, 3774), result.parts.map { it.frameIndex })
        assertEquals(listOf(1, 4, 4), result.parts.map { it.libraryId })
        assertTrue(result.missingLibraryKeys.isEmpty())
    }

    @Test fun hitActionNumbersMatchDelphiCalcActorFrameBranches() {
        assertEquals(
            listOf(1, 2, 3, 4, 6, 7),
            HumActorEffectSceneBuilder.HitAction.values().map { it.effectNumber }
        )
    }

    @Test fun hitSixAndSevenRequireMagic2WithoutSuppressingBody() {
        val result = HumActorEffectSceneBuilder.append(
            base = baseScene(),
            input = HumActorEffectSceneBuilder.Input(
                direction = 1,
                hitAction = HumActorEffectSceneBuilder.HitAction.CRUSH_HIT,
                actionFrameOffset = 2
            ),
            libraryIds = mapOf("WMagicImages" to 4)
        )

        assertEquals(listOf(HumLayerComposition.Layer.BODY), result.parts.map { it.layer })
        assertEquals(setOf("WMagic2Images"), result.missingLibraryKeys)
    }

    @Test fun absentOrInvalidEffectStateDoesNotAppendAnOverlay() {
        val inactive = HumActorEffectSceneBuilder.append(
            baseScene(),
            HumActorEffectSceneBuilder.Input(direction = 0),
            mapOf("WMagicImages" to 4, "WMagic2Images" to 5)
        )
        val invalidDirection = HumActorEffectSceneBuilder.append(
            baseScene(),
            HumActorEffectSceneBuilder.Input(
                direction = 8,
                hitAction = HumActorEffectSceneBuilder.HitAction.POWER_HIT,
                weaponBreakFrame = 0
            ),
            mapOf("WMagicImages" to 4)
        )
        assertEquals(1, inactive.parts.size)
        assertEquals(1, invalidDirection.parts.size)
    }
}
