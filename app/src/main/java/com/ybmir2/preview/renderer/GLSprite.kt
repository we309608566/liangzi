package com.ybmir2.preview.renderer

class GLSprite(
    val rgba: ByteArray,
    val width: Int,
    val height: Int,
    val hotX: Int,
    val hotY: Int,
    val blendMode: Int
) {
    val byteWeight: Long
        get() = rgba.size.toLong()
}
