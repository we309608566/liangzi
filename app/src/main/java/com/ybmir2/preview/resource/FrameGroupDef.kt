package com.ybmir2.preview.resource

enum class FramePlayMode { LOOP, ONCE }

data class FrameGroupDef(
    val index: Int, val name: String, val wilKey: String,
    val startFrame: Int, val totalFrame: Int, val intervalMs: Int, val layer: Int,
    val playMode: FramePlayMode = FramePlayMode.LOOP
) {
    init {
        require(index >= 0 && startFrame >= 0 && totalFrame >= 0)
        require(intervalMs > 0)
        require(layer >= 0) { "layer ordinal must be non-negative" }
        Math.addExact(startFrame, totalFrame)
    }
}
