package com.ybmir2.preview.logic

/**
 * Source-faithful state for THumActor's weapon-break overlay.
 *
 * DoWeaponBreakEffect sets the active flag and frame zero, but does not reset
 * m_dwWeaponpEffectTime. start() therefore preserves the previous tick value.
 * THumActor.Run advances only when GetTickCount - lastTick is strictly > 120ms
 * and disables the effect after the fifth increment.
 */
object HumWeaponBreakClock {
    const val FRAME_TIME_MS = 120
    const val FRAME_COUNT = 5

    data class State(
        val active: Boolean = false,
        val currentFrame: Int = 0,
        val lastAdvanceAtMs: Long = 0L
    )

    /** Mirrors DoWeaponBreakEffect: activate at frame zero, keep the clock. */
    fun start(state: State): State = state.copy(active = true, currentFrame = 0)

    /** Mirrors the THumActor.Run timer branch using a monotonic millisecond clock. */
    fun tick(state: State, nowMs: Long): State {
        if (!state.active || nowMs - state.lastAdvanceAtMs <= FRAME_TIME_MS) return state
        val nextFrame = state.currentFrame + 1
        return state.copy(
            active = nextFrame < FRAME_COUNT,
            currentFrame = nextFrame,
            lastAdvanceAtMs = nowMs
        )
    }

    /** Null means DrawChr must not submit the weapon-break overlay. */
    fun visibleFrame(state: State): Int? = if (state.active) state.currentFrame else null
}
