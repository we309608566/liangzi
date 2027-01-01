package com.mir2.preview

/** Pure WIL record arithmetic; indexed 8-bit rows are packed, 16-bit RGB565 rows are DWORD-aligned. */
internal object WilFormat {
    fun rowBytes(width: Int, bytesPerPixel: Int): Int {
        require(width > 0) { "width must be positive" }
        require(bytesPerPixel == 1 || bytesPerPixel == 2) { "unsupported bytesPerPixel=$bytesPerPixel" }
        val packed = Math.multiplyExact(width, bytesPerPixel)
        return if (bytesPerPixel == 1) packed else (packed + 3) / 4 * 4
    }

    /** RGB565 as used by the anniversary Android port; zero is transparent. */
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
