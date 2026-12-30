package com.ybmir2.preview.renderer

class GLSprite(
    val rgba: ByteArray,
    val width: Int,
    val height: Int,
    val hotX: Int,
    val hotY: Int,
    val blendMode: Int,
    /** Source action-table metadata; renderer convention is intentionally not inferred. */
    val layer: Int = 0,
    val hotspotOffsetX: Int = 0,
    val hotspotOffsetY: Int = 0
) {
    val byteWeight: Long
        get() = rgba.size.toLong()
}
