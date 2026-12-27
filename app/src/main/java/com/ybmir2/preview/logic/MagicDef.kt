package com.ybmir2.preview.logic

/**
 * Verified, static description of one independently-played Magic animation.
 *
 * startIndex/frameCount/frameTimeMs/loop/layer must come from a verified
 * original configuration or an explicitly validated mapping. No defaults are
 * supplied because guessing these values would produce plausible but incorrect
 * animation playback.
 */
data class MagicDef(
    val magicId: Int,
    val name: String,
    val startIndex: Int,
    val frameCount: Int,
    val frameTimeMs: Int,
    val loop: Boolean,
    val layer: Int,
    val x: Int = 0,
    val y: Int = 0
) {
    init {
        require(magicId >= 0) { "magicId must be non-negative" }
        require(name.isNotBlank()) { "Magic name must not be blank" }
        require(startIndex >= 0) { "startIndex must be non-negative" }
        require(frameCount > 0) { "frameCount must be positive" }
        require(frameTimeMs > 0) { "frameTimeMs must be positive" }
        require(layer >= 0) { "layer must be non-negative" }
        require(startIndex.toLong() + frameCount - 1 <= Int.MAX_VALUE) {
            "Magic sprite index range overflows Int"
        }
    }
}
