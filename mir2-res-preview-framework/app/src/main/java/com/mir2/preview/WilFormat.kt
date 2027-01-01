package com.mir2.preview

/** Pure WIL record arithmetic; rows are tightly packed, not BMP/DIB padded. */
internal object WilFormat {
    fun rowBytes(width: Int, bytesPerPixel: Int): Int {
        require(width > 0) { "width must be positive" }
        require(bytesPerPixel == 1 || bytesPerPixel == 2) { "unsupported bytesPerPixel=$bytesPerPixel" }
        return Math.multiplyExact(width, bytesPerPixel)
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
