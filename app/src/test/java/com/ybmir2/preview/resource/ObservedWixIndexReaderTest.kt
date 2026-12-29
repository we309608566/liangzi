package com.ybmir2.preview.resource

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ObservedWixIndexReaderTest {
    private val signature = "#INDX v1.0-WEMADE Entertainment inc.".toByteArray(Charsets.US_ASCII)

    private fun fixture(vararg offsets: Int): ByteArray {
        val bytes = ByteArray(48 + offsets.size * 4)
        signature.copyInto(bytes)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(36, 7) // Uninterpreted sample-specific header field.
            putInt(40, 1234) // Uninterpreted sample-specific header field.
            putInt(44, offsets.size)
            offsets.forEachIndexed { index, value -> putInt(48 + index * 4, value) }
        }
        return bytes
    }

    @Test fun readsRawLittleEndianEntriesWithoutInterpretingOtherHeaderFields() {
        val index = ObservedWixIndexReader.read(fixture(1080, 5348, 9616), 20_000)
        assertEquals(listOf(1080L, 5348L, 9616L), index.rawOffsets)
    }

    @Test fun rejectsTruncatedHeaderAndWrongSignature() {
        assertThrows(IllegalArgumentException::class.java) {
            ObservedWixIndexReader.read(ByteArray(47), 1000)
        }
        val bad = fixture(1080).also { it[0] = 0 }
        assertThrows(IllegalArgumentException::class.java) {
            ObservedWixIndexReader.read(bad, 2000)
        }
    }

    @Test fun rejectsCountThatDoesNotMatchFileLength() {
        val bad = fixture(1080).also {
            ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(44, 2)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ObservedWixIndexReader.read(bad, 2000)
        }
    }

    @Test fun rejectsUnorderedOrOutOfBoundsEntries() {
        assertThrows(IllegalArgumentException::class.java) {
            ObservedWixIndexReader.read(fixture(1080, 1080), 2000)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ObservedWixIndexReader.read(fixture(1080, 2001), 2000)
        }
    }
}
