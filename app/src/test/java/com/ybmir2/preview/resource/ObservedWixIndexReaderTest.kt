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
            putInt(36, 7); putInt(40, 1234); putInt(44, offsets.size)
            offsets.forEachIndexed { index, value -> putInt(48 + index * 4, value) }
        }
        return bytes
    }
    @Test fun readsRawEntries() {
        val index = ObservedWixIndexReader.read(fixture(1080, 5348, 9616), 20_000)
        assertEquals(listOf(1080L, 5348L, 9616L), index.rawOffsets)
        assertEquals(3, index.totalEntries)
        assertEquals(listOf(0, 1, 2), index.entries.map { it.rawIndex })
        assertEquals(listOf(0, 1, 2), index.entries.map { it.validIndex })
        assertEquals(mapOf(0 to 0, 1 to 1, 2 to 2), index.rawToValidIndex)
    }
    @Test fun rejectsTruncatedAndWrongSignature() {
        assertThrows(IllegalArgumentException::class.java) { ObservedWixIndexReader.read(ByteArray(47), 1000) }
        val bad = fixture(1080).also { it[0] = 0 }
        assertThrows(IllegalArgumentException::class.java) { ObservedWixIndexReader.read(bad, 2000) }
    }
    @Test fun rejectsCountMismatch() {
        val bad = fixture(1080).also { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(44, 2) }
        assertThrows(IllegalArgumentException::class.java) { ObservedWixIndexReader.read(bad, 2000) }
    }
    @Test fun filtersOutOfRangeAndNonIncreasingEntries() {
        val index = ObservedWixIndexReader.read(fixture(1080, 2001, 1500, 99_999), 20_000)
        assertEquals(listOf(1080L, 2001L), index.rawOffsets)
        assertEquals(listOf(0, 1), index.entries.map { it.rawIndex })
        assertEquals(listOf(0, 1), index.entries.map { it.validIndex })
        assertEquals(listOf(2, 3), index.rejectedEntries)
        assertEquals(listOf(0, 1), index.entries.map { it.rawIndex })
        assertEquals(listOf(0, 1), index.entries.map { it.validIndex })
        assertEquals(mapOf(0 to 0, 1 to 1), index.rawToValidIndex)
    }
    @Test fun identifiesWiliAndKeepsItOutOfLegacyParser() {
        val wili = "WILI".toByteArray()
        assertEquals(ObservedWixIndexReader.Variant.WILI, ObservedWixIndexReader.detectVariant(wili))
        val error = assertThrows(IllegalArgumentException::class.java) {
            ObservedWixIndexReader.read(wili, 2000)
        }
        org.junit.Assert.assertTrue(error.message!!.contains("WILI 暂不支持"))
    }
    @Test fun rejectsWhenNoEntryIsValid() {
        assertThrows(IllegalArgumentException::class.java) { ObservedWixIndexReader.read(fixture(0, 2001), 2000) }
    }
}
