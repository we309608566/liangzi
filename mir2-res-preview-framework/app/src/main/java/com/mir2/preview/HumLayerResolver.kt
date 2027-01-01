package com.mir2.preview

/** Original MShare.GetWHumImg and THumActor hair indexing from mir2-applem2 Actor/MShare.pas, commit 357777f8aaa35f3fb519d33e0105e5d6299e0ef1. */
object HumLayerResolver {
    const val FRAMES_PER_DIRECTION_SET = 600
    const val HAIR_FRAMES_PER_STYLE = 920
    const val FIRST_HUM_LIBRARY_DRESS_COUNT = 24

    /** Data/Hum.wil is g_WHums[0]: only Dress 0..23 are present in the verified sample. */
    fun bodyFrameIndex(dress: Int, frameInHumSet: Int, dressCount: Int): Int? {
        if (dress !in 0 until minOf(dressCount, FIRST_HUM_LIBRARY_DRESS_COUNT)) return null
        if (frameInHumSet !in 0 until FRAMES_PER_DIRECTION_SET) return null
        return FRAMES_PER_DIRECTION_SET * dress + frameInHumSet
    }

    /**
     * THumActor sets m_nHairOffset = HUMHAIRANFRAME * m_btHair (920 * hairFeature)
     * and the normal non-horse/non-Cbo path requests m_nHairOffset + CurrentFrame.
     * Sex is not part of this normal hair index formula.
     */
    fun hairFrameIndex(hairStyle: Int, frameInHumSet: Int, hairStyleCount: Int): Int? {
        if (hairStyle <= 0 || hairStyle >= hairStyleCount) return null
        if (frameInHumSet !in 0 until FRAMES_PER_DIRECTION_SET) return null
        return HAIR_FRAMES_PER_STYLE * hairStyle + frameInHumSet
    }
}
