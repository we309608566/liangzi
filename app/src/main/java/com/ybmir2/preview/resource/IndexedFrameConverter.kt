package com.ybmir2.preview.resource

import java.nio.ByteBuffer
import java.nio.ByteOrder

data class RgbaSpriteFrame(
    val width: Int,
    val height: Int,
    val hotX: Int,
    val hotY: Int,
    val rgba: ByteArray
)

object IndexedFrameConverter {
    /**
     * Native payload: LE int32 width/height/hotX/hotY, then row-major palette indices.
     * RGBQUAD bytes are B,G,R,reserved. The reserved byte is deliberately ignored.
     * The display policy requested by the preview spec is index 0 transparent and
     * vertically flipped rows; this is a preview policy, not a claim about every client build.
     */
    fun toRgba(nativeFrame: ByteArray, bgraPalette: ByteArray): RgbaSpriteFrame {
        require(nativeFrame.size >= 16) { "native frame metadata is truncated" }
        require(bgraPalette.size == 1024) { "embedded palette must be exactly 1024 bytes" }
        val header = ByteBuffer.wrap(nativeFrame, 0, 16).order(ByteOrder.LITTLE_ENDIAN)
        val width = header.int
        val height = header.int
        val hotX = header.int
        val hotY = header.int
        require(width > 0 && height > 0) { "frame dimensions are invalid" }
        val pixelCount = Math.multiplyExact(width.toLong(), height.toLong())
        require(pixelCount <= Int.MAX_VALUE && nativeFrame.size.toLong() == 16L + pixelCount) {
            "indexed pixel payload length does not match dimensions"
        }
        val rgba = ByteArray(Math.multiplyExact(pixelCount.toInt(), 4))
        for (y in 0 until height) {
            val sourceY = height - 1 - y
            for (x in 0 until width) {
                val sourceIndex = sourceY * width + x
                val paletteIndex = nativeFrame[16 + sourceIndex].toInt() and 0xff
                val paletteOffset = paletteIndex * 4
                val target = (y * width + x) * 4
                rgba[target] = bgraPalette[paletteOffset + 2]
                rgba[target + 1] = bgraPalette[paletteOffset + 1]
                rgba[target + 2] = bgraPalette[paletteOffset]
                rgba[target + 3] = if (paletteIndex == 0) 0 else 0xff.toByte()
            }
        }
        return RgbaSpriteFrame(width, height, hotX, hotY, rgba)
    }
}
