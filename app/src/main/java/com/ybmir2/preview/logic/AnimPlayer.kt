package com.ybmir2.preview.logic

/**
 * Time-driven frame cursor. Rendering is performed by the scene canvas; this class
 * only selects the source frame within the currently selected original action group.
 */
class AnimPlayer(
    private val onAutoNext: () -> Unit = {}
) {
    data class Group(
        val name: String,
        val frameIndices: List<Int>,
        val frameTimeMs: Int,
        val loopByDefault: Boolean,
        val usesTick: Int = 0,
        val direction: Int? = null,
        val layer: Int? = null,
        val attachmentMode: String? = null
    ) {
        init {
            require(frameIndices.isNotEmpty()) { "An action group must contain at least one frame" }
            require(frameTimeMs > 0) { "frameTimeMs must be positive" }
            require(frameIndices.all { it >= 0 }) { "Frame indices must be non-negative" }
            require(usesTick >= 0) { "usesTick must be non-negative" }
            require(direction == null || direction in 0..7) { "Direction must be in 0..7" }
            require(attachmentMode == null || attachmentMode.isNotBlank()) {
                "attachmentMode must not be blank"
            }
        }
    }

    private val supportedSpeeds = setOf(0.25f, 0.5f, 1.0f, 2.0f, 4.0f)
    var speed: Float = 1.0f
        set(value) {
            require(value in supportedSpeeds) { "Unsupported playback speed: $value" }
            field = value
        }
    var loop: Boolean = false
    var autoNext: Boolean = false
    var isPlaying: Boolean = true
        private set

    var group: Group? = null
        private set
    var framePosition: Int = 0
        private set
    private var lastTickNs: Long = 0L
    private var accumulatedNs: Long = 0L
    private var autoNextSent = false

    val sourceFrameIndex: Int?
        get() = group?.frameIndices?.getOrNull(framePosition)

    fun select(newGroup: Group, startPlaying: Boolean = true) {
        group = newGroup
        framePosition = 0
        accumulatedNs = 0L
        lastTickNs = 0L
        autoNextSent = false
        isPlaying = startPlaying
        loop = newGroup.loopByDefault
    }

    fun play() { if (group != null) isPlaying = true; lastTickNs = 0L }
    fun pause() { isPlaying = false; lastTickNs = 0L }
    fun reset() {
        framePosition = 0
        accumulatedNs = 0L
        lastTickNs = 0L
        autoNextSent = false
    }

    /** Advance using a monotonic clock value in nanoseconds. */
    fun tick(nowNs: Long): Int {
        val current = group ?: return framePosition
        if (!isPlaying) return framePosition
        if (lastTickNs == 0L) {
            lastTickNs = nowNs
            return framePosition
        }
        val delta = (nowNs - lastTickNs).coerceAtLeast(0L)
        lastTickNs = nowNs
        val frameDurationNs = (current.frameTimeMs * 1_000_000.0 / speed).toLong().coerceAtLeast(1L)
        accumulatedNs = (accumulatedNs + delta).coerceAtMost(frameDurationNs * current.frameIndices.size)
        while (accumulatedNs >= frameDurationNs && isPlaying) {
            accumulatedNs -= frameDurationNs
            if (framePosition + 1 < current.frameIndices.size) {
                framePosition++
            } else if (loop) {
                framePosition = 0
            } else {
                framePosition = current.frameIndices.lastIndex
                isPlaying = false
                accumulatedNs = 0L
                if (autoNext && !autoNextSent) {
                    autoNextSent = true
                    onAutoNext()
                }
            }
        }
        return framePosition
    }

    fun seekTo(position: Int): Int {
        val current = group ?: return framePosition
        framePosition = position.coerceIn(0, current.frameIndices.lastIndex)
        accumulatedNs = 0L
        lastTickNs = 0L
        autoNextSent = false
        return framePosition
    }

    fun stepForward(): Int {
        val current = group ?: return framePosition
        framePosition = (framePosition + 1).coerceAtMost(current.frameIndices.lastIndex)
        accumulatedNs = 0L
        lastTickNs = 0L
        return framePosition
    }

    fun stepBack(): Int {
        framePosition = (framePosition - 1).coerceAtLeast(0)
        accumulatedNs = 0L
        lastTickNs = 0L
        return framePosition
    }
}
