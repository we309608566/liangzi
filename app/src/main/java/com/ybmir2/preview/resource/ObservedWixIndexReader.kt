package com.ybmir2.preview.resource

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Recognizes the observed legacy WIX envelope; WILI is detected but never parsed as legacy. */
object ObservedWixIndexReader {
    private val SIGNATURE = "#INDX v1.0-WEMADE Entertainment inc.".toByteArray(Charsets.US_ASCII)
    private const val HEADER_BYTES = 48
    private const val COUNT_OFFSET = 44
    private const val ENTRIES_OFFSET = 48
    enum class Variant { LEGACY, WILI }
    data class Index(val rawOffsets: List<Long>, val totalEntries: Int, val rejectedEntries: List<Int>, val variant: Variant = Variant.LEGACY)

    fun read(wixBytes: ByteArray, wilLength: Long): Index {
        require(wilLength > 0L) { "paired WIL length must be positive" }
        require(wixBytes.size >= 4) { "WIX header is truncated" }
        if (wixBytes.copyOfRange(0, 4).contentEquals("WILI".toByteArray(Charsets.US_ASCII))) {
            throw IllegalArgumentException("WILI variant detected; legacy WIX entry layout must not be applied")
        }
        require(wixBytes.size >= HEADER_BYTES) { "legacy WIX header is truncated" }
        require(SIGNATURE.indices.all { wixBytes[it] == SIGNATURE[it] }) { "unsupported WIX signature" }
        val buffer = ByteBuffer.wrap(wixBytes).order(ByteOrder.LITTLE_ENDIAN)
        val count = buffer.getInt(COUNT_OFFSET).toLong() and 0xffff_ffffL
        require(count <= Int.MAX_VALUE.toLong()) { "WIX entry count is too large" }
        require(HEADER_BYTES.toLong() + count * 4L == wixBytes.size.toLong()) { "legacy WIX size does not match its declared entry count" }
        val offsets = ArrayList<Long>(count.toInt())
        val rejected = ArrayList<Int>()
        var previous = -1L
        for (index in 0 until count.toInt()) {
            val offset = buffer.getInt(ENTRIES_OFFSET + index * 4).toLong() and 0xffff_ffffL
            if (offset !in 1 until wilLength || offset <= previous) {
                rejected += index
                continue
            }
            offsets += offset
            previous = offset
        }
        require(offsets.isNotEmpty()) { "WIX contains no in-range, strictly increasing frame offsets" }
        return Index(offsets, count.toInt(), rejected)
    }
}
