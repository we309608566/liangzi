package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Test

class PortFrameClockTest {
    @Test
    fun advancesAtExactElapsedBoundaryAndRetainsAllMissedSteps() {
        assertEquals(0L, PortFrameClock.stepsDue(119L, 0L, 120L))
        assertEquals(1L, PortFrameClock.stepsDue(120L, 0L, 120L))
        assertEquals(2L, PortFrameClock.stepsDue(240L, 0L, 120L))
        assertEquals(4L, PortFrameClock.stepsDue(288L, 0L, 72L))
    }

    @Test
    fun rejectsInvalidIntervalsAndBackwardsTime() {
        assertEquals(0L, PortFrameClock.stepsDue(100L, 100L, 0L))
        assertEquals(0L, PortFrameClock.stepsDue(99L, 100L, 120L))
        assertEquals(0L, PortFrameClock.stepsDue(100L, 0L, -1L))
    }
}
