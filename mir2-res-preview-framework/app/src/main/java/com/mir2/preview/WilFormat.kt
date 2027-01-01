package com.mir2.preview

/** Pure WIL record arithmetic; each frame's row layout is selected from its physical record boundary. */
internal object WilFormat {
    fun rowBytes(width: Int, bytesPerPixel: Int): Int {
        require(width > 0) { "width must be positive" }
        require(bytesPerPixel == 1 || bytesPerPixel == 2) { "unsupported bytesPerPixel=$bytesPerPixel" }
        val packed = Math.multiplyExact(width, bytesPerPixel)
        return if (bytesPerPixel == 1) packed else dwordAlignedRowBytes(width, bytesPerPixel)
    }

    /** DWORD row alignment specified by the anniversary migration decoder and Delphi WidthBytes: ((width * bpp * 8 + 31) shr 5) * 4. */
    fun dwordAlignedRowBytes(width: Int, bytesPerPixel: Int): Int {
        require(width > 0) { "width must be positive" }
        require(bytesPerPixel == 1 || bytesPerPixel == 2) { "unsupported bytesPerPixel=$bytesPerPixel" }
        val packed = Math.multiplyExact(width, bytesPerPixel)
        return Math.addExact(packed, 3) / 4 * 4
    }

    /**
     * Select packed or DWORD-aligned rows from the actual payload size bounded by
     * the next physical WIX record. Exact matches win; when there is trailing
     * space, the primary source's DWORD layout is preferred.
     */
    fun resolveRowBytes(width: Int, height: Int, bytesPerPixel: Int, availablePixelBytes: Long): Int {
        require(width > 0 && height > 0) { "dimensions must be positive" }
        require(bytesPerPixel == 1 || bytesPerPixel == 2) { "unsupported bytesPerPixel=$bytesPerPixel" }
        require(availablePixelBytes >= 0L) { "availablePixelBytes must not be negative" }
        val packed = Math.multiplyExact(width, bytesPerPixel)
        val aligned = dwordAlignedRowBytes(width, bytesPerPixel)
        val packedSize = Math.multiplyExact(packed.toLong(), height.toLong())
        val alignedSize = Math.multiplyExact(aligned.toLong(), height.toLong())
        if (bytesPerPixel == 2) {
            // The original anniversary decoder's 16-bit path uses WidthBytes
            // (DWORD-aligned rows). Do not infer a packed RGB565 variant from
            // an offset gap; no real source sample has validated that variant.
            require(availablePixelBytes >= alignedSize) {
                "16-bit DWORD-aligned payload too small: available=$availablePixelBytes aligned=$alignedSize"
            }
            return aligned
        }
        return when {
            availablePixelBytes == packedSize -> packed
            availablePixelBytes == alignedSize -> aligned
            availablePixelBytes < packedSize -> throw IllegalArgumentException(
                "Pixel payload too small: available=$availablePixelBytes packed=$packedSize"
            )
            availablePixelBytes < alignedSize -> packed
            else -> aligned
        }
    }

    /** RGB565 as used by the anniversary client; zero is transparent. */
    fun rgb565ToArgb(value: Int): Int {
        if ((value and 0xffff) == 0) return 0
        val r5 = (value ushr 11) and 0x1f
        val g6 = (value ushr 5) and 0x3f
        val b5 = value and 0x1f
        val r = (r5 shl 3) or (r5 ushr 2)
        val g = (g6 shl 2) or (g6 ushr 4)
        val b = (b5 shl 3) or (b5 ushr 2)
        return (0xff shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun payloadFits(pixelOffset: Long, pixelLength: Long, recordEnd: Long): Boolean {
        if (pixelOffset < 0L || pixelLength < 0L || recordEnd < pixelOffset) return false
        return pixelLength <= recordEnd - pixelOffset
    }

    /** Sort physical record offsets; WIX logical frame order is not always file-offset order. */
    fun sortedRecordOffsets(offsets: LongArray, minimumOffset: Long = 1080L): LongArray =
        offsets.filter { it >= minimumOffset }.distinct().sorted().toLongArray()

    /** Finds the next physical record boundary, independent of WIX logical frame ordering. */
    fun nextRecordEnd(sortedOffsets: LongArray, currentOffset: Long, fileLength: Long): Long? {
        if (currentOffset < 1080L || currentOffset >= fileLength || fileLength < 0L) return null
        val position = sortedOffsets.binarySearch(currentOffset)
        if (position < 0) return null
        val nextPosition = position + 1
        val end = if (nextPosition < sortedOffsets.size) sortedOffsets[nextPosition] else fileLength
        if (end <= currentOffset || end > fileLength) return null
        return end
    }
}
