package com.ybmir2.preview.logic

/**
 * A playable semantic action group. Optional fields retain source-specific metadata
 * through the UI, cache and player layers instead of dropping it at conversion time.
 */
data class AnimGroupDef(
    val libraryName: String,
    val name: String,
    val startIndex: Int,
    val frameCount: Int,
    val frameTimeMs: Long,
    val loop: Boolean,
    val usesTick: Int = 0,
    val direction: Int? = null,
    val layer: Int? = null,
    val attachmentMode: String? = null
) {
    val indices: List<Int> get() = (startIndex until (startIndex + frameCount)).toList()

    fun toPlayerGroup() = AnimPlayer.Group(
        name = name,
        frameIndices = indices,
        frameTimeMs = frameTimeMs.toInt(),
        loopByDefault = loop,
        usesTick = usesTick,
        direction = direction,
        layer = layer,
        attachmentMode = attachmentMode
    )
}
