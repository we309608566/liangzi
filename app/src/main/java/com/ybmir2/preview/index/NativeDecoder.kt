package com.ybmir2.preview.index

import java.nio.ByteBuffer
import java.nio.ByteOrder

data class NativeFrame(
    val width: Int, val height: Int, val hotX: Int, val hotY: Int, val rgba: ByteArray
)

object NativeDecoder {
    init { System.loadLibrary("ybmir2native") }
    private external fun nativeDetectVariant(path: String): Int
    private external fun nativeGetFrameCount(wilPath: String, wixPath: String): Int
    private external fun nativeDecodeFrame(wilPath: String, wixPath: String, frameIndex: Int): ByteArray?

    fun detectVariant(path: String): Variant = when (nativeDetectVariant(path)) {
        1 -> Variant.LEGACY
        2 -> Variant.WILI
        else -> Variant.UNKNOWN
    }

    fun frameCount(wilPath: String, wixPath: String): Int = nativeGetFrameCount(wilPath, wixPath)

    fun decodeFrame(wilPath: String, wixPath: String, frameIndex: Int): NativeFrame? {
        val packed = nativeDecodeFrame(wilPath, wixPath, frameIndex) ?: return null
        if (packed.size < 16) return null
        val b = ByteBuffer.wrap(packed).order(ByteOrder.LITTLE_ENDIAN)
        val width = b.int; val height = b.int; val hotX = b.int; val hotY = b.int
        if (width <= 0 || height <= 0 || width.toLong() * height.toLong() * 4L != (packed.size - 16).toLong()) return null
        val rgba = ByteArray(packed.size - 16)
        b.get(rgba)
        return NativeFrame(width, height, hotX, hotY, rgba)
    }

    enum class Variant { UNKNOWN, LEGACY, WILI }
}
