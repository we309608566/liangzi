package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WilFormatTest {
    @Test
    fun usesPackedRowsWithoutBmpPadding() {
        assertEquals(1, WilFormat.rowBytes(1, 1))
        assertEquals(3, WilFormat.rowBytes(3, 1))
        assertEquals(6, WilFormat.rowBytes(3, 2))
        assertEquals(8, WilFormat.rowBytes(4, 2))
    }

    @Test
    fun preventsPixelPayloadFromCrossingNextWixOffset() {
        assertTrue(WilFormat.payloadFits(1088L, 1L, 1089L))
        assertTrue(WilFormat.payloadFits(1088L, 6L, 1094L))
        assertFalse(WilFormat.payloadFits(1088L, 4L, 1091L))
    }
    @Test
    fun nextRecordBoundarySkipsEmptyWixSlots() {
        val offsets = longArrayOf(1080L, 0L, 0L, 1100L, 0L, 1150L)
        assertEquals(1100L, WilFormat.nextRecordEnd(offsets, 0, 1200L))
        assertEquals(1150L, WilFormat.nextRecordEnd(offsets, 3, 1200L))
        assertEquals(1200L, WilFormat.nextRecordEnd(offsets, 5, 1200L))
        assertEquals(null, WilFormat.nextRecordEnd(offsets, 1, 1200L))
    }

    @Test
    fun rejectsNonMonotonicOrOutOfFileWixOffsets() {
        assertEquals(null, WilFormat.nextRecordEnd(longArrayOf(1100L, 1090L), 0, 1200L))
        assertEquals(null, WilFormat.nextRecordEnd(longArrayOf(1300L), 0, 1200L))
    }

}
