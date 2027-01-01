package com.mir2.preview

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OriginalFrameClockTest {
    @Test
    fun frameAdvancesOnlyAfterStrictFtimeBoundary() {
        assertFalse(OriginalFrameClock.isFrameDue(1000L, 1000L, 120L))
        assertFalse(OriginalFrameClock.isFrameDue(1120L, 1000L, 120L))
        assertTrue(OriginalFrameClock.isFrameDue(1121L, 1000L, 120L))
    }

    @Test
    fun invalidOrBackwardsClockValuesNeverAdvance() {
        assertFalse(OriginalFrameClock.isFrameDue(1001L, 1000L, 0L))
        assertFalse(OriginalFrameClock.isFrameDue(1001L, 1000L, -1L))
        assertFalse(OriginalFrameClock.isFrameDue(999L, 1000L, 120L))
    }
}
