package com.mir2.preview

/** RGB and RGBQUAD palette decoder with the original transparent index zero. */
internal object WilPalette {
    fun decode(bytes: ByteArray): IntArray {
        require(bytes.size == 768 || bytes.size == 1024) {
            "Unsupported PAL size: ${bytes.size}; only 768-byte RGB or 1024-byte RGBQUAD is accepted"
        }
        val rgbQuad = bytes.size == 1024
        return IntArray(256) { index ->
            val offset = index * if (rgbQuad) 4 else 3
            val r: Int
            val g: Int
            val b: Int
            if (rgbQuad) {
                b = bytes[offset].toInt() and 255
                g = bytes[offset + 1].toInt() and 255
                r = bytes[offset + 2].toInt() and 255
            } else {
                r = bytes[offset].toInt() and 255
                g = bytes[offset + 1].toInt() and 255
                b = bytes[offset + 2].toInt() and 255
            }
            ((if (index == 0) 0 else 255) shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
}
