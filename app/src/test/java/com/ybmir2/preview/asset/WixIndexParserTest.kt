package com.ybmir2.preview.asset

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WixIndexParserTest {
    private val parser = WixIndexParser()

    @Test fun readsVerifiedWemadeIndexEnvelope() {
        val result = parser.parse(fixture(3, intArrayOf(1080, 2048, 4096)), 8192)
        assertEquals(WixIndexParser.SIGNATURE_TEXT, result.signature)
        assertEquals(listOf(1080L, 2048L, 4096L), result.offsets)
    }
    @Test fun derivesEntryByteRangesWithoutInterpretingFrameSemantics() {
        val result = parser.parse(fixture(3, intArrayOf(100, 100, 300)), 500)
        val ranges = result.entryRanges(500)
        assertEquals(listOf(0L, 200L, 200L), ranges.map { it.length })
        assertEquals(500L, ranges.last().endExclusive)
    }
    @Test fun rejectsUnknownSignature() {
        val bytes = fixture(1, intArrayOf(64)); bytes[0] = 0x24
        assertThrows(IllegalArgumentException::class.java) { parser.parse(bytes, 1024) }
    }
    @Test fun rejectsTruncatedOffsetTable() {
        assertThrows(IllegalArgumentException::class.java) { parser.parse(fixture(2, intArrayOf(64)), 1024) }
    }
    @Test fun rejectsOutOfRangeAndNonMonotonicOffsets() {
        assertThrows(IllegalArgumentException::class.java) { parser.parse(fixture(1, intArrayOf(2048)), 1024) }
        assertThrows(IllegalArgumentException::class.java) { parser.parse(fixture(2, intArrayOf(100, 80)), 1024) }
    }
    @Test fun rejectsWixInputAboveSixteenMiB() {
        val oversized = ByteArray(WixIndexParser.MAX_INDEX_BYTES.toInt() + 1)
        WixIndexParser.SIGNATURE_TEXT.toByteArray(Charsets.US_ASCII).copyInto(oversized)
        assertThrows(IllegalArgumentException::class.java) { parser.parse(oversized, 0) }
    }
    private fun fixture(count: Int, offsets: IntArray): ByteArray {
        val bytes = ByteArray(WixIndexParser.HEADER_SIZE + offsets.size * 4)
        WixIndexParser.SIGNATURE_TEXT.toByteArray(Charsets.US_ASCII).copyInto(bytes)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(WixIndexParser.COUNT_OFFSET, count)
        offsets.forEachIndexed { i, value -> buffer.putInt(WixIndexParser.HEADER_SIZE + i * 4, value) }
        return bytes
    }
}
