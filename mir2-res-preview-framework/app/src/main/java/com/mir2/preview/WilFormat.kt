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
}
