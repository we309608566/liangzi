package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveFrameSetBudgetTest {
    @Test
    fun activeSetAndDecodedCacheShareOneThirtyTwoMiBBudget() {
        assertEquals(BitmapFrameCache.DEFAULT_MAX_BYTES, ActiveFrameSetBudget.MAX_BYTES)
    }

    @Test
    fun keepsEveryLayerWhenCombinedBitmapBytesFitBudget() {
        val selected = ActiveFrameSetBudget.select(
            bodyBytes = 8L * 1024L * 1024L,
            hairBytes = 4L * 1024L * 1024L,
            weaponBytes = 2L * 1024L * 1024L,
            overlayBytes = 1L * 1024L * 1024L
        )
        assertTrue(selected.keepHair)
        assertTrue(selected.keepWeapon)
        assertTrue(selected.keepOverlay)
    }

    @Test
    fun dropsOverlayThenWeaponThenHairUntilBodySetFits() {
        val selected = ActiveFrameSetBudget.select(
            bodyBytes = 20L * 1024L * 1024L,
            hairBytes = 8L * 1024L * 1024L,
            weaponBytes = 8L * 1024L * 1024L,
            overlayBytes = 4L * 1024L * 1024L
        )
        assertFalse(selected.keepOverlay)
        assertFalse(selected.keepWeapon)
        assertTrue(selected.keepHair)
    }

    @Test
    fun bodyAlwaysSurvivesWhenOptionalLayersAreTooLarge() {
        val selected = ActiveFrameSetBudget.select(
            bodyBytes = 20L * 1024L * 1024L,
            hairBytes = 16L * 1024L * 1024L,
            weaponBytes = 16L * 1024L * 1024L,
            overlayBytes = 16L * 1024L * 1024L
        )
        assertFalse(selected.keepOverlay)
        assertFalse(selected.keepWeapon)
        assertFalse(selected.keepHair)
    }

    @Test
    fun rejectsInvalidBodyBudgetAndNegativeLayerWeights() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            ActiveFrameSetBudget.select(0L, 0L, 0L, 0L)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            ActiveFrameSetBudget.select(1024L, -1L, 0L, 0L)
        }
    }
}
