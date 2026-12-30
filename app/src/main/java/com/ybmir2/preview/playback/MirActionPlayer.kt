package com.ybmir2.preview.playback

/**
 * Describes one legacy Mir2 action block in a WIL image library.
 *
 * Each direction owns a stride of (frameCount + skip) raw images. Only the
 * first frameCount images in that stride are played; skip is padding between
 * direction blocks, not extra animation frames.
 */
data class MirActionSpec(
    val startRawIndex: Int,
    val frameCount: Int,
    val skip: Int,
    val frameDelayMs: Int,
    val directionCount: Int = 8,
    val loop: Boolean = true
) {
    init {
        require(startRawIndex >= 0) { "startRawIndex must not be negative" }
        require(frameCount > 0) { "frameCount must be positive" }
        require(skip >= 0) { "skip must not be negative" }
        require(frameDelayMs > 0) { "frameDelayMs must be positive" }
        require(directionCount > 0) { "directionCount must be positive" }
        require(startRawIndex.toLong() + directionCount.toLong() * (frameCount + skip) <= Int.MAX_VALUE) {
            "action frame range overflows Int"
        }
    }

    val directionStride: Int get() = frameCount + skip

    fun rawFrameIndex(direction: Int, animationFrame: Int): Int {
        require(direction in 0 until directionCount) { "direction is outside this action's direction range" }
        require(animationFrame in 0 until frameCount) { "animationFrame is outside this action's frame range" }
        return startRawIndex + direction * directionStride + animationFrame
    }
}

/** Time-based action player. All layers can share one instance to stay frame-synchronised. */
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

    init {
        speed = initialSpeed
    }

    fun tick(deltaMs: Long): Int {
        if (!playing || action.frameCount <= 1 || deltaMs <= 0) return currentFrame
        elapsedMs += deltaMs.coerceAtMost(1000L) * speed
        val duration = action.frameDelayMs.toDouble()
        val steps = (elapsedMs / duration).toLong()
        if (steps <= 0L) return currentFrame
        elapsedMs -= steps * duration
        val next = currentFrame.toLong() + steps
        if (next < action.frameCount) {
            currentFrame = next.toInt()
        } else if (action.loop) {
            currentFrame = (next % action.frameCount).toInt()
        } else {
            currentFrame = action.frameCount - 1
            playing = false
            elapsedMs = 0.0
        }
        return currentFrame
    }

    fun rawFrameIndex(direction: Int): Int = action.rawFrameIndex(direction, currentFrame)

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
