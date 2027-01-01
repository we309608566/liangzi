package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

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
    fun rejectsAGroupWhoseWixSlotHasAHeaderButTruncatedPixelPayload() {
        val wil = File.createTempFile("mir2-truncated-group-", ".wil")
        val wix = File.createTempFile("mir2-truncated-group-", ".wix")
        try {
            val wilBytes = ByteArray(1100)
            "#ILIB".toByteArray(Charsets.US_ASCII).copyInto(wilBytes, 0)
            val header = ByteBuffer.wrap(wilBytes).order(ByteOrder.LITTLE_ENDIAN)
            header.putInt(40, 1)
            header.putInt(44, 2)
            header.putInt(48, 256)
            header.putInt(52, 1024)
            // Frame 0 is a complete 1x1 indexed image (four-byte aligned row).
            header.putShort(1080, 1)
            header.putShort(1082, 1)
            // Frame 1 has a valid 8-byte record header but no pixel payload.
            header.putShort(1092, 1)
            header.putShort(1094, 1)
            wil.writeBytes(wilBytes)

            val wixBytes = ByteArray(56)
            "#INDX".toByteArray(Charsets.US_ASCII).copyInto(wixBytes, 0)
            val index = ByteBuffer.wrap(wixBytes).order(ByteOrder.LITTLE_ENDIAN)
            index.putInt(44, 2)
            index.putInt(48, 1080)
            index.putInt(52, 1092)
            wix.writeBytes(wixBytes)

            WilLibrary(wil, wix).use { library ->
                assertTrue(library.hasImage(0))
                assertTrue(library.hasImage(1))
                assertTrue(library.hasValidFrame(0))
                assertFalse(library.hasValidFrame(1))
                val groups = CompleteFrameGroupValidator.completeGroups(
                    library.indexEntryCount, 2, library::hasValidFrame
                )
                assertTrue(groups.isEmpty())
            }
        } finally {
            wil.delete()
            wix.delete()
        }
    }

    @Test
    fun rejectsInvalidSizesAndEmptyIndex() {
        assertTrue(CompleteFrameGroupValidator.completeGroups(0, 600) { true }.isEmpty())
        assertTrue(CompleteFrameGroupValidator.completeGroups(1200, 0) { true }.isEmpty())
        assertTrue(CompleteFrameGroupValidator.completeGroups(599, 600) { true }.isEmpty())
    }
}
