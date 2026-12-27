package com.ybmir2.preview.logic

/**
 * Lifecycle-owned wing animation state for the Hum scene preview.
 *
 * seed() corresponds to the actor's creation-time tick origin. Action changes
 * do not reset it because Delphi shares m_dwFrameTick across wing branches.
 */
class HumWingPreviewRuntime {
    data class Snapshot(
        val frame: Int = 0,
        val lastTickMs: Long = 0L,
        val alternateFlag: Boolean = false
    ) {
        fun asClockState() = HumWingAnimationClock.State(frame, lastTickMs, alternateFlag)
    }

    @Volatile
    private var current = Snapshot()

    @Synchronized
    fun seed(nowMs: Long) {
        current = Snapshot(lastTickMs = nowMs)
    }

    @Synchronized
    fun tick(
        effectFeature: Int,
        actorFrame: Int,
        actorFrameTimeMs: Int,
        nowMs: Long
    ): Snapshot {
        val next = HumWingAnimationClock.tick(
            current.asClockState(), effectFeature, actorFrame, actorFrameTimeMs, nowMs
        )
        current = Snapshot(next.frame, next.lastTickMs, next.alternateFlag)
        return current
    }

    fun snapshot(): Snapshot = current

    @Synchronized
    fun reset() {
        current = Snapshot()
    }
}
