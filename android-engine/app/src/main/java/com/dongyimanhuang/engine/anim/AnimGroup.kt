package com.dongyimanhuang.engine.anim

/**
 * A configured animation definition: a sprite index range plus playback timing.
 * The range must come from an authoritative game/config table, not image scanning.
 */
data class AnimGroup(
    val libFileName: String,
    val groupTitle: String,
    val startFrameIndex: Int,
    val frameCount: Int,
    val isLoop: Boolean,
    /** Per-frame durations in milliseconds; when absent, defaultFrameDelayMs is used. */
    val frameDelaysMs: List<Int> = emptyList(),
    val defaultFrameDelayMs: Int = 100
) {
    init {
        require(startFrameIndex >= 0) { "startFrameIndex must be non-negative" }
        require(frameCount > 0) { "frameCount must be positive" }
        require(defaultFrameDelayMs > 0) { "defaultFrameDelayMs must be positive" }
        require(frameDelaysMs.isEmpty() || frameDelaysMs.size == frameCount) {
            "frameDelaysMs must be empty or contain exactly frameCount values"
        }
        require(frameDelaysMs.all { it > 0 }) { "frame delays must be positive" }
    }

    fun delayForFrame(offset: Int): Int =
        frameDelaysMs.getOrNull(offset) ?: defaultFrameDelayMs
}
