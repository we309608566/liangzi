package com.mir2.preview

/** Elapsed-time frame clock used by the anniversary Android port's Hum renderer. */
internal object PortFrameClock {
    /** Returns all complete frame intervals since the retained start timestamp. */
    fun stepsDue(nowMs: Long, startedAtMs: Long, frameTimeMs: Long): Long {
        if (frameTimeMs <= 0L || nowMs < startedAtMs) return 0L
        return (nowMs - startedAtMs) / frameTimeMs
    }
}
