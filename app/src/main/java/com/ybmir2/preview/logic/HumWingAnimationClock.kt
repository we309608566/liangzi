package com.ybmir2.preview.logic

/**
 * The wing counter used by THumActor.DefaultMotion / LoadSurface.
 * The caller seeds lastTickMs from the actor lifecycle (THumActor.Create).
 * m_dwFrameTick is shared by the ordinary and feature-50 branches.
 */
object HumWingAnimationClock {
    data class State(
        val frame: Int = 0,
        val lastTickMs: Long = 0L,
        val alternateFlag: Boolean = false
    )

    fun tick(
        state: State,
        effectFeature: Int,
        actorFrame: Int,
        actorFrameTimeMs: Int,
        nowMs: Long
    ): State {
        if (effectFeature <= 0 || actorFrame !in 0..599) return state
        if (effectFeature == 50) {
            if (actorFrame > 536 || nowMs - state.lastTickMs <= 100L) return state
            return if (state.frame < 19) {
                state.copy(frame = state.frame + 1, lastTickMs = nowMs)
            } else {
                state.copy(frame = 0, lastTickMs = nowMs, alternateFlag = !state.alternateFlag)
            }
        }
        if (actorFrame >= 64 || nowMs - state.lastTickMs <= actorFrameTimeMs.toLong()) return state
        return state.copy(
            frame = if (state.frame < 7) state.frame + 1 else 0,
            lastTickMs = nowMs
        )
    }
}
