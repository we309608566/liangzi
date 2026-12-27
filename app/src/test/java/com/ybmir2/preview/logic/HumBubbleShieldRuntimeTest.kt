package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HumBubbleShieldRuntimeTest {
    @Test fun generalClockAdvancesWhileShieldOverlayIsDisabled() {
        val runtime = HumBubbleShieldRuntime()
        runtime.seed(1_000L)
        runtime.tick(1_120L)
        assertEquals(0, runtime.snapshot().clock.generalAnimationCount)
        runtime.tick(1_121L)
        assertEquals(1, runtime.snapshot().clock.generalAnimationCount)
        assertFalse(runtime.hasActiveShield)
    }

    @Test fun shieldToggleDoesNotResetSharedGeneralClock() {
        val runtime = HumBubbleShieldRuntime()
        runtime.seed(0L)
        runtime.tick(121L)
        runtime.setShieldActive(true)
        assertEquals(1, runtime.snapshot().clock.generalAnimationCount)
        assertTrue(runtime.hasActiveShield)
        runtime.setShieldActive(false)
        assertEquals(1, runtime.snapshot().clock.generalAnimationCount)
    }

    @Test fun struckEntryResetsOnlyStruckCounterAndSelectsStruckFrames() {
        val runtime = HumBubbleShieldRuntime()
        runtime.seed(0L)
        runtime.tick(121L)
        runtime.setShieldActive(true)
        runtime.beginStruck(200L)
        assertEquals(1, runtime.snapshot().clock.generalAnimationCount)
        assertEquals(0, runtime.snapshot().clock.bubbleStruck)
        assertTrue(runtime.snapshot().currentActionIsStruck)
        assertEquals(3900, HumBubbleShieldResolver.resolve(
            true, true, runtime.snapshot().clock.bubbleStruck, 1
        )!!.frameIndex)
        runtime.tick(321L)
        assertEquals(3901, HumBubbleShieldResolver.resolve(
            true, true, runtime.snapshot().clock.bubbleStruck, 2
        )!!.frameIndex)
        runtime.finishStruck()
        assertFalse(runtime.snapshot().currentActionIsStruck)
    }
}
