package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WilFormatTest {
    @Test
    fun keepsIndexedRowsPackedAndAlignsRgb565RowsToDword() {
        assertEquals(1, WilFormat.rowBytes(1, 1))
        assertEquals(3, WilFormat.rowBytes(3, 1))
        assertEquals(4, WilFormat.rowBytes(1, 2))
        assertEquals(8, WilFormat.rowBytes(3, 2))
        assertEquals(8, WilFormat.rowBytes(4, 2))
        assertEquals(12, WilFormat.rowBytes(5, 2))
    }

    @Test
    fun decodesRgb565AndTreatsZeroAsTransparent() {
        assertEquals(0, WilFormat.rgb565ToArgb(0))
        assertEquals(0xffff0000.toInt(), WilFormat.rgb565ToArgb(0xf800))
        assertEquals(0xff00ff00.toInt(), WilFormat.rgb565ToArgb(0x07e0))
        assertEquals(0xff0000ff.toInt(), WilFormat.rgb565ToArgb(0x001f))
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
