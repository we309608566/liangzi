package com.ybmir2.preview.playback

/**
 * One direction of one verified action. Frame order is supplied by the action
 * lookup table; this type never derives indices from a stride or direction.
 */
class MirActionSpec(
    frameIndices: List<Int>,
    val frameDelayMs: Int,
    val loop: Boolean
) {
    val frameIndices: List<Int> = java.util.Collections.unmodifiableList(frameIndices.toList())
    val frameCount: Int get() = frameIndices.size

    init {
        require(this.frameIndices.isNotEmpty()) { "frameIndices must not be empty" }
        require(this.frameIndices.all { it >= 0 }) { "frame indices must not be negative" }
        require(frameDelayMs > 0) { "frameDelayMs must be positive" }
    }

    fun rawFrameIndex(animationFrame: Int): Int {
        require(animationFrame in frameIndices.indices) { "animationFrame is outside this action's frame range" }
        return frameIndices[animationFrame]
    }
}

/** Time-based player over the exact raw frame list supplied by the verified table. */
class MirActionPlayer(
    val action: MirActionSpec,
    initialSpeed: Float = 1f
) {
    var playing: Boolean = true
    var speed: Float = initialSpeed
        set(value) {
            require(value.isFinite() && value > 0f) { "speed must be finite and positive" }
            field = value.coerceIn(0.25f, 4f)
        }
    var currentFrame: Int = 0
        private set
    private var elapsedMs = 0.0

    init { speed = initialSpeed }

    fun tick(deltaMs: Long): Int {
        if (!playing || action.frameCount <= 1 || deltaMs <= 0) return currentFrame
        elapsedMs += deltaMs.coerceAtMost(1000L) * speed
        val steps = (elapsedMs / action.frameDelayMs.toDouble()).toLong()
        if (steps <= 0L) return currentFrame
        elapsedMs -= steps * action.frameDelayMs.toDouble()
        val next = currentFrame.toLong() + steps
        if (next < action.frameCount) currentFrame = next.toInt()
        else if (action.loop) currentFrame = (next % action.frameCount).toInt()
        else {
            currentFrame = action.frameCount - 1
            playing = false
            elapsedMs = 0.0
        }
        return currentFrame
    }

    fun rawFrameIndex(): Int = action.rawFrameIndex(currentFrame)

    fun reset() {
        currentFrame = 0
        elapsedMs = 0.0
        playing = true
    }

    fun stepForward(): Int {
        currentFrame = if (currentFrame + 1 < action.frameCount) currentFrame + 1
        else if (action.loop) 0 else action.frameCount - 1
        elapsedMs = 0.0
        return currentFrame
    }

    fun stepBackward(): Int {
        currentFrame = if (currentFrame > 0) currentFrame - 1
        else if (action.loop) action.frameCount - 1 else 0
        elapsedMs = 0.0
        return currentFrame
    }
}
