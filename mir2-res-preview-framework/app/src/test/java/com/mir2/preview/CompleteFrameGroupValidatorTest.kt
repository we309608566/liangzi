package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompleteFrameGroupValidatorTest {
    @Test
    fun acceptsOnlyFullGroupsWithEveryImageSlotPresent() {
        val groups = CompleteFrameGroupValidator.completeGroups(
            indexEntryCount = 1850,
            groupSize = 600
        ) { index -> index != 42 && index != 1210 }

        assertEquals(setOf(1), groups)
    }

    @Test
    fun acceptsAllCompleteGroupsAndIgnoresTrailingPartialGroup() {
        val groups = CompleteFrameGroupValidator.completeGroups(
            indexEntryCount = 1250,
            groupSize = 600
        ) { true }

        assertEquals(setOf(0, 1), groups)
    }

    @Test
    fun rejectsInvalidSizesAndEmptyIndex() {
        assertTrue(CompleteFrameGroupValidator.completeGroups(0, 600) { true }.isEmpty())
        assertTrue(CompleteFrameGroupValidator.completeGroups(1200, 0) { true }.isEmpty())
        assertTrue(CompleteFrameGroupValidator.completeGroups(599, 600) { true }.isEmpty())
    }
}
