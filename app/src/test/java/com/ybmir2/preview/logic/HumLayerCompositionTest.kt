package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class HumLayerCompositionTest {
    @Test fun weaponOrderZeroPlacesWeaponBehindBodyAndHair() {
        val layers = HumLayerComposition.resolve(
            HumLayerComposition.Input(
                bodyPresent = true,
                hairPresent = true,
                weaponPresent = true,
                weaponHidden = false,
                weaponOrder = 0
            )
        )
        assertEquals(
            listOf(
                HumLayerComposition.Layer.BACK_WEAPON,
                HumLayerComposition.Layer.BODY,
                HumLayerComposition.Layer.HAIR
            ),
            layers
        )
    }

    @Test fun weaponOrderOnePlacesWeaponInFrontOfBodyAndHair() {
        val layers = HumLayerComposition.resolve(
            HumLayerComposition.Input(
                bodyPresent = true,
                hairPresent = true,
                weaponPresent = true,
                weaponHidden = false,
                weaponOrder = 1
            )
        )
        assertEquals(
            listOf(
                HumLayerComposition.Layer.BODY,
                HumLayerComposition.Layer.HAIR,
                HumLayerComposition.Layer.FRONT_WEAPON
            ),
            layers
        )
    }

    @Test fun weaponGlimmerFollowsTheWeaponAtEitherDepth() {
        val behind = HumLayerComposition.resolve(
            HumLayerComposition.Input(true, true, true, false, 0, true)
        )
        val front = HumLayerComposition.resolve(
            HumLayerComposition.Input(true, true, true, false, 1, true)
        )
        assertEquals(
            listOf(
                HumLayerComposition.Layer.BACK_WEAPON,
                HumLayerComposition.Layer.WEAPON_GLIMMER,
                HumLayerComposition.Layer.BODY,
                HumLayerComposition.Layer.HAIR
            ),
            behind
        )
        assertEquals(
            listOf(
                HumLayerComposition.Layer.BODY,
                HumLayerComposition.Layer.HAIR,
                HumLayerComposition.Layer.FRONT_WEAPON,
                HumLayerComposition.Layer.WEAPON_GLIMMER
            ),
            front
        )
    }

    @Test fun hiddenMissingOrUnknownOrderWeaponIsNotDrawn() {
        val hidden = HumLayerComposition.resolve(HumLayerComposition.Input(true, false, true, true, 1))
        val missing = HumLayerComposition.resolve(HumLayerComposition.Input(true, false, false, false, 1))
        val unknown = HumLayerComposition.resolve(HumLayerComposition.Input(true, false, true, false, null))
        assertEquals(listOf(HumLayerComposition.Layer.BODY), hidden)
        assertEquals(listOf(HumLayerComposition.Layer.BODY), missing)
        assertEquals(listOf(HumLayerComposition.Layer.BODY), unknown)
    }

    @Test fun frameResolverUsesTheDelphiWorderTable() {
        val behind = HumLayerComposition.resolveForFrame(0, 0, true, true, true, false)
        val front = HumLayerComposition.resolveForFrame(0, 8, true, true, true, false)
        assertEquals(listOf(HumLayerComposition.Layer.BACK_WEAPON, HumLayerComposition.Layer.BODY, HumLayerComposition.Layer.HAIR), behind)
        assertEquals(listOf(HumLayerComposition.Layer.BODY, HumLayerComposition.Layer.HAIR, HumLayerComposition.Layer.FRONT_WEAPON), front)
    }

    @Test fun absentBodyAndHairDoNotCreatePlaceholderLayers() {
        assertEquals(
            emptyList<HumLayerComposition.Layer>(),
            HumLayerComposition.resolve(HumLayerComposition.Input(false, false, false, false, null))
        )
    }
}
