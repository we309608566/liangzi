package com.mir2.preview

/** Original THumActor hair library index formula from Actor.pas. */
object HumLayerResolver {
    const val FRAMES_PER_DIRECTION_SET = 600

    fun bodyFrameIndex(dress: Int, frameInHumSet: Int, dressCount: Int): Int? {
        if (dress !in 0 until dressCount || frameInHumSet !in 0 until FRAMES_PER_DIRECTION_SET) return null
        return FRAMES_PER_DIRECTION_SET * dress + frameInHumSet
    }

    /**
     * hairStyle 0 means no hair. Positive styles use two 600-frame sex slots.
     * hairStyleCount is derived from Hair.WIX entries / (600 * 2).
     */
    fun hairFrameIndex(hairStyle: Int, sex: Int, frameInHumSet: Int, hairStyleCount: Int): Int? {
        if (hairStyle <= 0 || hairStyle >= hairStyleCount) return null
        if (sex !in 0..1 || frameInHumSet !in 0 until FRAMES_PER_DIRECTION_SET) return null
        return FRAMES_PER_DIRECTION_SET * (hairStyle * 2 + sex) + frameInHumSet
    }
}
