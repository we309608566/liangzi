package com.ybmir2.preview.logic

/**
 * Verified description of one independently-played Magic animation.
 * wilAssetKey selects the exact WIL/WIX library; it must match the key used
 * by the sprite-library registry (for example "Magic" or "Magic2").
 *
 * Frame metadata must come from a verified original configuration/mapping.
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
        require(magicId >= 0) { "magicId must be non-negative" }
        require(name.isNotBlank()) { "Magic name must not be blank" }
        require(wilAssetKey.isNotBlank()) { "wilAssetKey must not be blank" }
        require(startIndex >= 0) { "startIndex must be non-negative" }
        require(frameCount > 0) { "frameCount must be positive" }
        require(frameTimeMs > 0) { "frameTimeMs must be positive" }
        require(layer >= 0) { "layer must be non-negative" }
        require(startIndex.toLong() + frameCount - 1 <= Int.MAX_VALUE) {
            "Magic sprite index range overflows Int"
        }
    }
}
