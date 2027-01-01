package com.mir2.preview

/**
 * Hum body and hair indexing from the second-priority original client
 * lzxsz/MIR2, Actor.pas and ClMain.pas, pinned commit
 * 98711dad31567d9a7e272956f6c5a2487000848.
 *
 * The primary 10th-anniversary Android port uses the concrete default hair
 * sample at index 1200 + frame; that is style 1, sex 0 under the original
 * 600 * (style * 2 + sex) indexing formula.
 */
object HumLayerResolver {
    const val FRAMES_PER_DIRECTION_SET = 600
    const val FIRST_HUM_LIBRARY_DRESS_COUNT = 24

    /** Original GetWHumImg uses Data/Hum.wil at 600 * Dress + nFrame for FileIdx < 50. */
    fun bodyFrameIndex(dress: Int, frameInHumSet: Int, dressCount: Int): Int? {
        if (dress !in 0 until minOf(dressCount, FIRST_HUM_LIBRARY_DRESS_COUNT)) return null
        if (frameInHumSet !in 0 until FRAMES_PER_DIRECTION_SET) return null
        return FRAMES_PER_DIRECTION_SET * dress + frameInHumSet
    }

    /**
     * Original Actor.pas computes m_nHairOffset = 600 * (hairStyle * 2 + sex).
     * Style 0 means no hair. Hair.wil stores three styles for both sexes.
     */
    fun hairFrameIndex(hairStyle: Int, sex: Int, frameInHumSet: Int, hairStyleCount: Int): Int? {
        if (hairStyle <= 0 || hairStyle >= hairStyleCount) return null
        if (sex !in 0..1 || frameInHumSet !in 0 until FRAMES_PER_DIRECTION_SET) return null
        return FRAMES_PER_DIRECTION_SET * (hairStyle * 2 + sex) + frameInHumSet
    }
}
