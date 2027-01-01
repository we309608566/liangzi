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

    /** Finds the next non-empty WIX record boundary, skipping zero/empty slots. */
    fun nextRecordEnd(offsets: LongArray, index: Int, fileLength: Long): Long? {
        if (index !in offsets.indices || fileLength < 0L) return null
        val current = offsets[index]
        if (current < 1080L || current >= fileLength) return null
        for (nextIndex in index + 1 until offsets.size) {
            val next = offsets[nextIndex]
            if (next < 1080L) continue
            if (next <= current || next > fileLength) return null
            return next
        }
        return fileLength
    }
}
