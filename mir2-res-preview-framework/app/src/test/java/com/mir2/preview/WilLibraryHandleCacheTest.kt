package com.mir2.preview

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WilLibraryHandleCacheTest {
    @Test
    fun reusesOpenReaderAndEvictsLeastRecentlyUsedPairWithinBound() {
        val root = Files.createTempDirectory("mir2-wil-handle-cache").toFile()
        val first = createPair(root, "Hum")
        val second = createPair(root, "Hair")
        val cache = WilLibraryHandleCache(maxOpenLibraries = 1)
        try {
            assertEquals(1, cache.withLibrary(first.first, first.second) { it.indexEntryCount })
            assertEquals(1, cache.withLibrary(first.first, first.second) { it.indexEntryCount })
            assertEquals(1, cache.size())

            cache.withLibrary(second.first, second.second) { assertEquals(1, it.indexEntryCount) }
            assertEquals(1, cache.size())

            // The first pair was evicted and must be reopened; the bound remains one.
            cache.withLibrary(first.first, first.second) { assertEquals(1, it.indexEntryCount) }
            assertEquals(1, cache.size())
        } finally {
            cache.close()
            root.deleteRecursively()
        }
        assertThrows(IllegalStateException::class.java) {
            cache.withLibrary(first.first, first.second) { it.indexEntryCount }
        }
    }

    private fun createPair(root: File, name: String): Pair<File, File> {
        val wil = File(root, "$name.wil")
        val wix = File(root, "$name.wix")
        val wilBytes = ByteArray(1089)
        "#ILIB".toByteArray(Charsets.US_ASCII).copyInto(wilBytes, 0)
        ByteBuffer.wrap(wilBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(40, 1) // non-zero version: eight-byte frame header
            putInt(44, 1)
            putInt(48, 256)
            putInt(52, 1024)
            putShort(1080, 1)
            putShort(1082, 1)
        }
        wilBytes[1088] = 0
        wil.writeBytes(wilBytes)

        val wixBytes = ByteArray(52)
        "#INDX".toByteArray(Charsets.US_ASCII).copyInto(wixBytes, 0)
        ByteBuffer.wrap(wixBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(44, 1)
            putInt(48, 1080)
        }
        wix.writeBytes(wixBytes)
        return wil to wix
    }
}
