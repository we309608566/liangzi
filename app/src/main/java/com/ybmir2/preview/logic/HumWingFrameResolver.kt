package com.ybmir2.preview.logic

/** Source-backed frame addressing for THumActor wing/equipment overlays. */
object HumWingFrameResolver {
    enum class Placement { BEHIND_ACTOR, FRONT_ACTOR, SPECIAL_EFFECT_OVERLAY }
    data class FrameRef(val libraryKey: String, val frameIndex: Int, val placement: Placement, val frameTimeMs: Int)

    /** The caller supplies decoded Effectfeature and animation counters; no activation is inferred. */
    fun resolve(effectFeature: Int, direction: Int, currentFrame: Int, wingFrame: Int): FrameRef? {
        if (effectFeature <= 0 || direction !in 0..7 || currentFrame !in 0..599) return null
        if (effectFeature == 50) {
            if (currentFrame > 536 || wingFrame !in 0..19) return null
            return FrameRef("WEffectImg", 352 + wingFrame, Placement.SPECIAL_EFFECT_OVERLAY, 100)
        }
        val offset = (effectFeature - 1) * 600
        val frameIndex = if (currentFrame < 64) {
            if (wingFrame !in 0..7) return null
            offset + direction * 8 + wingFrame
        } else offset + currentFrame
        val placement = if (direction in 3..5) Placement.BEHIND_ACTOR else Placement.FRONT_ACTOR
        return FrameRef("WHumWingImages", frameIndex, placement, 0) // 0 = actor's current frame time
    }
}
