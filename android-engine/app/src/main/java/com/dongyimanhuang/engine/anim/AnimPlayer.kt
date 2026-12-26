package com.dongyimanhuang.engine.anim

/**
 * Plays a configured animation definition. One-shot groups stop on their final
 * sprite; looping groups wrap to the first sprite. Frame timing comes from the
 * definition when supplied, rather than assuming every frame has one duration.
 */
class AnimPlayer(private val definition: AnimGroup) {
    constructor(start: Int, count: Int, loop: Boolean = true) : this(
        AnimGroup(
            libFileName = "",
            groupTitle = "animation",
            startFrameIndex = start,
            frameCount = count,
            isLoop = loop
        )
    )

    private var offset = 0
    private var accumulatedMs = 0L
    var speed = 1f
        set(value) { field = value.coerceIn(0.25f, 8f) }
    var playing = true
        private set
    var isFinished = false
        private set

    val currentFrameIndex: Int
        get() = definition.startFrameIndex + offset

    val currentFrameOffset: Int
        get() = offset

    fun reset() {
        offset = 0
        accumulatedMs = 0L
        isFinished = false
        playing = true
    }

    fun setPlaying(value: Boolean) {
        if (!isFinished) playing = value
    }

    fun update(deltaMs: Long): Int {
        if (definition.frameCount <= 0 || !playing || isFinished) return currentFrameIndex
        accumulatedMs += deltaMs.coerceIn(0L, 250L)
        while (playing && !isFinished) {
            val interval = (definition.delayForFrame(offset) / speed)
                .toLong().coerceAtLeast(1L)
            if (accumulatedMs < interval) break
            accumulatedMs -= interval
            if (offset + 1 < definition.frameCount) {
                offset++
            } else if (definition.isLoop) {
                offset = 0
            } else {
                offset = definition.frameCount - 1
                isFinished = true
                playing = false
            }
        }
        return currentFrameIndex
    }
}
