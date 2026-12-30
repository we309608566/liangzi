package com.ybmir2.preview.playback

class AnimationPlayer(
    val frameCount: Int,
    val frameDelayMs: Int,
    loopEnabled: Boolean = true
) {
    var playing: Boolean = true
    var loopEnabled: Boolean = loopEnabled
    var speed: Float = 1.0f
        set(value) { field = value.coerceIn(0.25f, 4.0f) }
    var currentFrame: Int = 0
        private set

    private var elapsedMs = 0.0

    init {
        require(frameCount > 0)
        require(frameDelayMs > 0)
    }

    fun tick(deltaMs: Long): Int {
        if (!playing || frameCount <= 1 || deltaMs <= 0) return currentFrame
        elapsedMs += deltaMs.coerceAtMost(1000L) * speed
        val frameDuration = frameDelayMs.toDouble()
        while (elapsedMs >= frameDuration) {
            elapsedMs -= frameDuration
            if (currentFrame + 1 < frameCount) currentFrame++
            else if (loopEnabled) currentFrame = 0
            else {
                currentFrame = frameCount - 1
                playing = false
                elapsedMs = 0.0
                break
            }
        }
        return currentFrame
    }

    fun stepForward(): Int {
        currentFrame = if (currentFrame + 1 < frameCount) currentFrame + 1
        else if (loopEnabled) 0 else frameCount - 1
        elapsedMs = 0.0
        return currentFrame
    }

    fun stepBackward(): Int {
        currentFrame = if (currentFrame > 0) currentFrame - 1
        else if (loopEnabled) frameCount - 1 else 0
        elapsedMs = 0.0
        return currentFrame
    }

    fun reset() {
        currentFrame = 0
        elapsedMs = 0.0
    }
}
