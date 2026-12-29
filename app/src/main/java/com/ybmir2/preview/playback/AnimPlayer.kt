package com.ybmir2.preview.playback

import com.ybmir2.preview.resource.FrameGroupDef
import com.ybmir2.preview.resource.FramePlayMode

class AnimPlayer(val group: FrameGroupDef) {
    var currentFrameOffset: Int = 0
        private set
    var isFinished: Boolean = false
        private set
    private var lastTimeMs: Long? = null

    fun reset() {
        currentFrameOffset = 0
        isFinished = false
        lastTimeMs = null
    }

    fun tick(nowMs: Long) {
        if (group.totalFrame <= 0 || isFinished) return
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

        if (group.playMode == FramePlayMode.ONCE) {
            val remaining = group.totalFrame - 1 - currentFrameOffset
            val advance = minOf(steps, remaining.toLong()).toInt()
            currentFrameOffset += advance
            if (currentFrameOffset == group.totalFrame - 1) isFinished = true
        } else {
            val frameSteps = steps % group.totalFrame.toLong()
            currentFrameOffset = ((currentFrameOffset.toLong() + frameSteps) % group.totalFrame).toInt()
        }
        // Preserve fractional elapsed time across ticks.
        lastTimeMs = nowMs - (delta % interval)
    }

    fun getCurrentGlobalFrameIndex(): Int = group.startFrame + currentFrameOffset
}
