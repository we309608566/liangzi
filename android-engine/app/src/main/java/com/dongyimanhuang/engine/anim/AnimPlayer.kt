package com.dongyimanhuang.engine.anim

class AnimPlayer(var start: Int, var count: Int, var loop: Boolean = true) {
    constructor(group: AnimGroup) : this(group.startFrameIndex, group.frameCount, group.isLoop)

    private var offset = 0
    private var accumulatedMs = 0L
    var speed = 1f
        set(value) { field = value.coerceIn(0.25f, 8f) }
    var playing = true

    fun reset() { offset = 0; accumulatedMs = 0L }

    fun update(deltaMs: Long): Int {
        if (count <= 0) return start
        if (!playing) return start + offset
        accumulatedMs += deltaMs.coerceIn(0L, 250L)
        val interval = (100f / speed).toLong().coerceAtLeast(1L)
        while (accumulatedMs >= interval) {
            accumulatedMs -= interval
            if (offset + 1 < count) offset++ else if (loop) offset = 0
        }
        return start + offset
    }
}
