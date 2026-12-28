package com.ybmir2.preview.playback

import com.ybmir2.preview.resource.FrameGroupDef

class AnimPlayer(val group: FrameGroupDef) {
    var currentFrameOffset: Int = 0
        private set
    private var lastTimeMs: Long? = null

    fun reset() {
        currentFrameOffset = 0
        lastTimeMs = null
    }

    fun tick(nowMs: Long) {
        if (group.totalFrame <= 0) return
        val previous = lastTimeMs
        if (previous == null) {
            lastTimeMs = nowMs
            return
        }
        if (nowMs <= previous) return

        val delta = try {
            Math.subtractExact(nowMs, previous)
        } catch (_: ArithmeticException) {
            Long.MAX_VALUE
        }
        val interval = group.intervalMs.toLong()
        val steps = delta / interval
        if (steps <= 0L) return

        val frameSteps = steps % group.totalFrame.toLong()
        currentFrameOffset = ((currentFrameOffset.toLong() + frameSteps) % group.totalFrame).toInt()
        // Keep the fractional interval remainder so frequent ticks do not lose elapsed time.
        lastTimeMs = nowMs - (delta % interval)
    }

    fun getCurrentGlobalFrameIndex(): Int = group.startFrame + currentFrameOffset
}
