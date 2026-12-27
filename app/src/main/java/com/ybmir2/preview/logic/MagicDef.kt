package com.ybmir2.preview.logic

/**
 * Verified description of one independently-played Magic animation.
 * wilAssetKey selects the exact WIL/WIX library; it must match the key used
 * by the sprite-library registry (for example "Magic" or "Magic2").
 *
 * Frame metadata must come from a verified original configuration/mapping.
 * layer is an internal sort key; its numeric value is not proven to match original-client layer numbers.
 */
data class MagicDef(
    val magicId: Int,
    val name: String,
    val wilAssetKey: String,
    val startIndex: Int,
    val frameCount: Int,
    val frameTimeMs: Int,
    val loop: Boolean,
    val layer: Int
) {
    init {
        require(wilAssetKey.isNotBlank()) { "wilAssetKey must not be blank" }
        require(startIndex >= 0) { "startIndex must be non-negative" }
        require(frameCount > 0) { "frameCount must be positive" }
        require(frameTimeMs > 0) { "frameTimeMs must be positive" }
        require(startIndex.toLong() + frameCount - 1 <= Int.MAX_VALUE) {
            "Magic sprite index range overflows Int"
        }
    }
}
