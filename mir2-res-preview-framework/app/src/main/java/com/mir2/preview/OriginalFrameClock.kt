package com.mir2.preview

/**
 * Original Delphi Run loops advance only when GetTickCount delta is strictly
 * greater than ftime, then reset the frame timestamp to the current tick.
 * Choreographer merely supplies redraw opportunities; it is not the clock.
 */
internal object OriginalFrameClock {
    fun isFrameDue(nowMs: Long, previousFrameAtMs: Long, frameTimeMs: Long): Boolean {
        if (frameTimeMs <= 0L || nowMs < previousFrameAtMs) return false
        return nowMs - previousFrameAtMs > frameTimeMs
    }
}
