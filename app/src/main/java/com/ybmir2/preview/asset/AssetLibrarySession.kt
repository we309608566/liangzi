package com.ybmir2.preview.asset

import java.io.File
import java.io.RandomAccessFile

/**
 * Closes every resource, retaining [primary] as the original failure when supplied.
 * Later close failures are suppressed without self-suppression.
 */
internal fun closeResources(
    resources: Iterable<AutoCloseable>,
    primary: Throwable? = null
): Throwable? {
    var failure = primary
    resources.forEach { resource ->
        try {
            resource.close()
        } catch (error: Throwable) {
            if (failure == null) failure = error
            else if (failure !== error) failure!!.addSuppressed(error)
        }
    }
    return failure
}

/** Keeps the WIL and WIX file handles open for one selected library. */
class AssetLibrarySession private constructor(
    private val wil: RandomAccessFile,
    private val wix: RandomAccessFile,
    val ranges: List<WixIndexParser.EntryRange>,
    val header: WilFrameDecoder.Header,
    val palette: List<WilFrameDecoder.PaletteColor>,
    private val decoder: WilFrameDecoder
) : AutoCloseable {
    @Volatile private var closed = false

    @Synchronized
    fun decodeFrame(index: Int): WilFrameDecoder.Frame {
        check(!closed) { "Asset library session is closed" }
        val range = ranges.getOrNull(index) ?: throw IndexOutOfBoundsException("Frame index $index")
        require(range.length >= WilFrameDecoder.IMAGE_INFO_SIZE) { "WIL image record header is truncated" }
        require(range.length <= MAX_FRAME_RECORD_BYTES) { "Frame record exceeds safe read limit" }
        val bytes = ByteArray(range.length.toInt())
        wil.seek(range.start)
        wil.readFully(bytes)
        return decoder.decodeEntry(bytes)
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        closeResources(listOf(wix, wil))?.let { throw it }
    }

    companion object {
        private val MAX_WIX_BYTES = WixIndexParser.MAX_INDEX_BYTES
        private const val MAX_FRAME_RECORD_BYTES = WilFrameDecoder.MAX_FRAME_RECORD_BYTES

        fun open(wilFile: File, wixFile: File, parser: WixIndexParser, decoder: WilFrameDecoder): AssetLibrarySession {
            require(wilFile.isFile && wixFile.isFile) { "WIL/WIX pair is unavailable" }
            val wil = RandomAccessFile(wilFile, "r")
            var wix: RandomAccessFile? = null
            try {
                wix = RandomAccessFile(wixFile, "r")
                require(wix.length() in WixIndexParser.HEADER_SIZE.toLong()..MAX_WIX_BYTES) {
                    "WIX file size is outside the supported safety limit"
                }
                val wixBytes = ByteArray(wix.length().toInt())
                wix.seek(0)
                wix.readFully(wixBytes)
                val index = parser.parse(wixBytes, wil.length())
                val ranges = index.entryRanges(wil.length())
                require(ranges.isNotEmpty()) { "WIX index has no frame entries" }

                val prefixSize = WilFrameDecoder.MODERN_HEADER_SIZE + WilFrameDecoder.PALETTE_BYTES
                require(wil.length() >= prefixSize) { "WIL header or palette is incomplete" }
                val prefix = ByteArray(prefixSize)
                wil.seek(0)
                wil.readFully(prefix)
                val header = decoder.parseHeader(prefix)
                val palette = decoder.parsePalette(prefix, header)
                require(header.imageCount == 0 || ranges.size <= header.imageCount) {
                    "WIX entry count exceeds WIL image count"
                }
                return AssetLibrarySession(wil, wix, ranges, header, palette, decoder)
            } catch (error: Throwable) {
                closeResources(listOfNotNull(wix, wil), error)
                throw error
            }
        }
    }
}
