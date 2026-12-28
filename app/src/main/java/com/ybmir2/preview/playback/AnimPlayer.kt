package com.ybmir2.preview.playback

import com.ybmir2.preview.resource.FrameGroupDef

class AnimPlayer(val group: FrameGroupDef) {
    var currentFrameOffset: Int = 0
        private set
    private var lastTimeMs = 0L
    fun reset() { currentFrameOffset = 0; lastTimeMs = 0L }
    fun tick(nowMs: Long) {
        if (group.totalFrame <= 0) return
        if (lastTimeMs == 0L) { lastTimeMs = nowMs; return }
        val delta = (nowMs - lastTimeMs).coerceAtLeast(0L)
        if (delta >= group.intervalMs) {
            val steps = (delta / group.intervalMs).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            currentFrameOffset = (currentFrameOffset + steps) % group.totalFrame
            lastTimeMs += steps.toLong() * group.intervalMs
        }
    }
    fun getCurrentGlobalFrameIndex(): Int = group.startFrame + currentFrameOffset
}
