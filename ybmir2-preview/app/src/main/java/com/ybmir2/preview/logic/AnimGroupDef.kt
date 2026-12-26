package com.ybmir2.preview.logic

data class AnimGroupDef(
    val libraryName: String,
    val name: String,
    val startIndex: Int,
    val frameCount: Int,
    val frameTimeMs: Long,
    val loop: Boolean
) {
    val indices: List<Int> get() = (startIndex until (startIndex + frameCount)).toList()
    fun toPlayerGroup() = AnimPlayer.Group(name, indices, frameTimeMs.toInt(), loop)
}
