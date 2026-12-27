package com.ybmir2.preview.logic

/** Source-backed frame selection for THumActor's bubble-defence overlay. */
object HumBubbleShieldResolver {
    const val LIBRARY_KEY = "WMagicImages"
    const val BUBBLE_BASE = 3890
    const val STRUCK_BASE = 3900

    data class FrameRef(val libraryKey: String, val frameIndex: Int)

    fun resolve(
        stateActive: Boolean,
        currentActionIsStruck: Boolean,
        currentBubbleStruck: Int,
        generalAnimationCount: Int
    ): FrameRef? {
        if (!stateActive) return null
        val index = if (currentActionIsStruck && currentBubbleStruck < 3) {
            STRUCK_BASE + currentBubbleStruck
        } else {
            BUBBLE_BASE + (generalAnimationCount % 3)
        }
        return FrameRef(LIBRARY_KEY, index)
    }
}
