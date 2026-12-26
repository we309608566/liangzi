package com.dongyimanhuang.engine.anim

class AnimPlayer(private val group: AnimGroup) {
    private var currentFrameOffset = 0
    private var timeAcc = 0L

    var speed: Float = 1.0f
        set(value) { field = value.coerceAtLeast(0.1f) }

    private fun getFrameIntervalMs(): Long = (100L / speed).toLong().coerceAtLeast(1L)

    fun reset() {
        currentFrameOffset = 0
        timeAcc = 0L
    }

    fun update(deltaMs: Long): Int {
        if (group.frameCount <= 0) return group.startFrameIndex
        timeAcc += deltaMs.coerceAtLeast(0L)
        val interval = getFrameIntervalMs()
        while (timeAcc >= interval) {
            timeAcc -= interval
            if (currentFrameOffset < group.frameCount - 1) {
                currentFrameOffset++
            } else if (group.isLoop) {
                currentFrameOffset = 0
            } else {
                timeAcc = 0L
                break
            }
        }
        return group.startFrameIndex + currentFrameOffset
    }
}
