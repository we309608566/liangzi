package com.ybmir2.preview.resource

data class FrameGroupDef(
    val index: Int, val name: String, val wilKey: String,
    val startFrame: Int, val totalFrame: Int, val intervalMs: Int, val layer: Int
) {
    init {
        require(index >= 0 && startFrame >= 0 && totalFrame >= 0)
        require(intervalMs > 0)
        Math.addExact(startFrame, totalFrame)
    }
}
