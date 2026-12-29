package com.ybmir2.preview.resource

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Reads the empirically verified WIX index envelope seen in the Hum, Mon1 and Magic
 * samples in docs/WIL_WIX_REPOSITORY_EVIDENCE.md.
 *
 * This does not decode WIL records or assign meaning to the other header fields. The
 * returned values are raw little-endian 32-bit index entries; they are only checked for
 * strict ordering and to lie inside the paired WIL file's byte length.
 */
object ObservedWixIndexReader {
    private val SIGNATURE = "#INDX v1.0-WEMADE Entertainment inc.".toByteArray(Charsets.US_ASCII)
    private const val HEADER_BYTES = 48
    private const val COUNT_OFFSET = 44
    private const val ENTRIES_OFFSET = 48

    data class Index(val rawOffsets: List<Long>)

    fun read(wixBytes: ByteArray, wilLength: Long): Index {
        require(wilLength > 0L) { "paired WIL length must be positive" }
        require(wixBytes.size >= HEADER_BYTES) { "WIX header is truncated" }
        require(SIGNATURE.indices.all { wixBytes[it] == SIGNATURE[it] }) {
            "unsupported WIX signature"
        }

        val buffer = ByteBuffer.wrap(wixBytes).order(ByteOrder.LITTLE_ENDIAN)
        val count = buffer.getInt(COUNT_OFFSET).toLong() and 0xffff_ffffL
        require(count <= Int.MAX_VALUE.toLong()) { "WIX entry count is too large" }
        val expectedLength = HEADER_BYTES.toLong() + count * 4L
        require(expectedLength == wixBytes.size.toLong()) {
            "WIX size does not match its declared entry count"
        }

        val offsets = ArrayList<Long>(count.toInt())
        var previous = -1L
        for (index in 0 until count.toInt()) {
            val rawOffset = buffer.getInt(ENTRIES_OFFSET + index * 4).toLong() and 0xffff_ffffL
            require(rawOffset < wilLength) { "WIX entry $index lies outside the paired WIL file" }
            require(rawOffset > previous) { "WIX entries are not strictly increasing at $index" }
            offsets += rawOffset
            previous = rawOffset
        }
        return Index(offsets)
    }
}
