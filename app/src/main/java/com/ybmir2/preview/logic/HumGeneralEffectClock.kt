package com.ybmir2.preview.logic

/**
 * Mirrors the shared animation counters in THumActor.Run.
 * Entering SM_STRUCK resets only bubbleStruck and the shared tick origin.
 */
object HumGeneralEffectClock {
    const val FRAME_INTERVAL_MS = 120

    data class State(
        val generalAnimationCount: Int = 0,
        val bubbleStruck: Int = 0,
        val lastTickMs: Long = 0L
    )

    fun beginStruck(state: State, nowMs: Long): State =
        state.copy(bubbleStruck = 0, lastTickMs = nowMs)

    fun tick(state: State, nowMs: Long): State {
        if (nowMs - state.lastTickMs <= FRAME_INTERVAL_MS) return state
        val nextCount = state.generalAnimationCount + 1
        return state.copy(
            generalAnimationCount = if (nextCount > 100000) 0 else nextCount,
            bubbleStruck = state.bubbleStruck + 1,
            lastTickMs = nowMs
        )
    }
}
