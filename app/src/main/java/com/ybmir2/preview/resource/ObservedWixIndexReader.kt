package com.ybmir2.preview.resource

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Recognizes legacy WIX only. WILI is identified and deliberately isolated. */
object ObservedWixIndexReader {
    private val SIGNATURE = "#INDX v1.0-WEMADE Entertainment inc.".toByteArray(Charsets.US_ASCII)
    private const val HEADER_BYTES = 48
    private const val COUNT_OFFSET = 44
    private const val ENTRIES_OFFSET = 48

    enum class Variant { LEGACY, WILI }

    data class FrameEntry(
        /** Zero-based position in the original WIX file. */
        val rawIndex: Int,
        /** Dense position in the validated offsets passed to the legacy decoder. */
        val validIndex: Int,
        val offset: Long
    )

    data class Index(
        val rawOffsets: List<Long>,
        val totalEntries: Int,
        val rejectedEntries: List<Int>,
        val entries: List<FrameEntry>,
        val variant: Variant = Variant.LEGACY
    ) {
        val rawToValidIndex: Map<Int, Int> = entries.associate { it.rawIndex to it.validIndex }
    }

    fun detectVariant(wixBytes: ByteArray): Variant {
        require(wixBytes.size >= 4) { "WIX header is truncated" }
        return if (wixBytes[0] == 'W'.code.toByte() &&
            wixBytes[1] == 'I'.code.toByte() &&
            wixBytes[2] == 'L'.code.toByte() &&
            wixBytes[3] == 'I'.code.toByte()
        ) Variant.WILI else Variant.LEGACY
    }

    fun read(wixBytes: ByteArray, wilLength: Long): Index {
        require(wilLength > 0L) { "paired WIL length must be positive" }
        require(detectVariant(wixBytes) != Variant.WILI) {
            "WILI 暂不支持：recognized WILI variant; legacy entry parser skipped"
        }
        require(wixBytes.size >= HEADER_BYTES) { "legacy WIX header is truncated" }
        require(SIGNATURE.indices.all { wixBytes[it] == SIGNATURE[it] }) { "unsupported WIX signature" }
        val buffer = ByteBuffer.wrap(wixBytes).order(ByteOrder.LITTLE_ENDIAN)
        val count = buffer.getInt(COUNT_OFFSET).toLong() and 0xffff_ffffL
        require(count <= Int.MAX_VALUE.toLong()) { "WIX entry count is too large" }
        require(HEADER_BYTES.toLong() + count * 4L == wixBytes.size.toLong()) {
            "legacy WIX size does not match its declared entry count"
        }
        val offsets = ArrayList<Long>(count.toInt())
        val entries = ArrayList<FrameEntry>(count.toInt())
        val rejected = ArrayList<Int>()
        var previous = -1L
        for (rawIndex in 0 until count.toInt()) {
            val offset = buffer.getInt(ENTRIES_OFFSET + rawIndex * 4).toLong() and 0xffff_ffffL
            if (offset !in 1 until wilLength || offset <= previous) {
                rejected += rawIndex
                continue
            }
            val validIndex = offsets.size
            offsets += offset
            entries += FrameEntry(rawIndex, validIndex, offset)
            previous = offset
        }
        require(entries.isNotEmpty()) { "WIX contains no in-range, strictly increasing frame offsets" }
        return Index(offsets, count.toInt(), rejected, entries)
    }
}
