package com.ybmir2.preview.asset

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Parses only the verified WEMADE #INDX v1.0 envelope; never infers action groups. */
class WixIndexParser {
    data class EntryRange(val index: Int, val start: Long, val endExclusive: Long) {
        val length: Long get() = endExclusive - start
    }
    data class Index(val signature: String, val offsets: List<Long>) {
        fun entryRanges(wilLength: Long): List<EntryRange> {
            require(wilLength >= 0) { "Negative WIL length" }
            return offsets.mapIndexed { index, start ->
                val end = offsets.getOrNull(index + 1) ?: wilLength
                require(start <= end && end <= wilLength) { "Invalid WIL range at index $index" }
                EntryRange(index, start, end)
            }
        }
    }

    fun parseFiles(wixFile: File, wilFile: File): Index {
        require(wixFile.isFile) { "WIX file does not exist" }
        require(wilFile.isFile) { "WIL file does not exist" }
        require(wixFile.length() in HEADER_SIZE.toLong()..MAX_INDEX_BYTES) {
            "WIX file size is outside the supported safety limit"
        }
        return parse(wixFile.readBytes(), wilFile.length())
    }

    fun parse(bytes: ByteArray, wilLength: Long): Index {
        require(wilLength >= 0) { "Negative WIL length" }
        require(bytes.size >= HEADER_SIZE) { "WIX header is truncated" }
        require(bytes.size.toLong() <= MAX_INDEX_BYTES) { "WIX file exceeds the supported safety limit" }
        require(bytes.copyOfRange(0, SIGNATURE_SIZE).contentEquals(SIGNATURE)) { "Unsupported WIX signature" }
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val count = buffer.getInt(COUNT_OFFSET)
        require(count >= 0 && count <= MAX_ENTRIES) { "Invalid WIX entry count" }
        require(HEADER_SIZE.toLong() + count.toLong() * OFFSET_SIZE <= bytes.size.toLong()) { "WIX offset table is truncated" }
        val offsets = ArrayList<Long>(count)
        var previous = 0L
        repeat(count) { index ->
            val offset = buffer.getInt(HEADER_SIZE + index * OFFSET_SIZE).toLong() and 0xffffffffL
            require(offset <= wilLength) { "WIX offset $index exceeds WIL length" }
            require(index == 0 || offset >= previous) { "WIX offsets are not monotonic at $index" }
            offsets += offset
            previous = offset
        }
        return Index(SIGNATURE_TEXT, offsets)
    }

    companion object {
        const val HEADER_SIZE = 48
        const val SIGNATURE_SIZE = 36
        const val COUNT_OFFSET = 44
        const val OFFSET_SIZE = 4
        const val MAX_ENTRIES = 2_000_000
        const val MAX_INDEX_BYTES = 16L * 1024L * 1024L
        const val SIGNATURE_TEXT = "#INDX v1.0-WEMADE Entertainment inc."
        private val SIGNATURE = SIGNATURE_TEXT.toByteArray(Charsets.US_ASCII)
    }
}
