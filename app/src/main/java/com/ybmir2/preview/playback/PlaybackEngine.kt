package com.ybmir2.preview.playback

/** Timing metadata for one already-identified animation group. */
data class PlaybackGroupTiming(
    val frameCount: Int,
    val frameDurationMs: Long,
    val loop: Boolean = true
) {
    init {
        require(frameCount > 0) { "A playback group must contain at least one frame" }
        require(frameDurationMs > 0L) { "Frame duration must be positive" }
    }
}

/** Immutable playback cursor; frameIndex is local to the selected group. */
data class PlaybackCursor(
    val groupIndex: Int,
    val frameIndex: Int = 0,
    val elapsedInFrameMs: Double = 0.0,
    val isPlaying: Boolean = true
) {
    init {
        require(groupIndex >= 0) { "Group index must not be negative" }
        require(frameIndex >= 0) { "Frame index must not be negative" }
        require(elapsedInFrameMs.isFinite() && elapsedInFrameMs >= 0.0) {
            "Elapsed frame time must be finite and non-negative"
        }
    }
}

/**
 * Deterministic playback clock. It consumes caller-provided group timing only;
 * it never derives animation groups from WIX offsets or adjacent image indices.
 *
 * Work is bounded by the number of groups, not the number of elapsed frames.
 * This keeps recovery after a delayed UI tick from iterating once per missed frame.
 */
object PlaybackEngine {
    fun advance(
        cursor: PlaybackCursor,
        elapsedMs: Long,
        groups: List<PlaybackGroupTiming>,
        settings: PlaybackSettings
    ): PlaybackCursor {
        require(elapsedMs >= 0L) { "Elapsed time must not be negative" }
        require(groups.isNotEmpty()) { "At least one playback group is required" }
        require(cursor.groupIndex in groups.indices) { "Cursor group is out of range" }
        require(cursor.frameIndex in 0 until groups[cursor.groupIndex].frameCount) {
            "Cursor frame is out of range"
        }
        if (!cursor.isPlaying || elapsedMs == 0L) return cursor

        var groupIndex = cursor.groupIndex
        var frameIndex = cursor.frameIndex
        var remaining = cursor.elapsedInFrameMs + elapsedMs.toDouble()

        while (groupIndex in groups.indices) {
            val group = groups[groupIndex]
            val frameDuration = group.frameDurationMs.toDouble() / settings.speed

            if (settings.loopCurrentGroup && group.loop) {
                val cycleDuration = frameDuration * group.frameCount
                val phase = (frameIndex * frameDuration + remaining) % cycleDuration
                val nextFrame = (phase / frameDuration).toInt().coerceIn(0, group.frameCount - 1)
                val elapsedInFrame = phase - nextFrame * frameDuration
                return PlaybackCursor(groupIndex, nextFrame, elapsedInFrame, isPlaying = true)
            }

            val framesUntilGroupEnd = group.frameCount - frameIndex
            val timeUntilGroupEnd = frameDuration * framesUntilGroupEnd
            if (remaining < timeUntilGroupEnd) {
                val advancedFrames = (remaining / frameDuration).toInt()
                frameIndex += advancedFrames
                remaining -= advancedFrames * frameDuration
                return PlaybackCursor(groupIndex, frameIndex, remaining, isPlaying = true)
            }

            remaining -= timeUntilGroupEnd
            if (settings.autoNextGroup && groupIndex + 1 < groups.size) {
                groupIndex++
                frameIndex = 0
            } else {
                return PlaybackCursor(
                    groupIndex,
                    group.frameCount - 1,
                    0.0,
                    isPlaying = false
                )
            }
        }

        // The loop above either returns a cursor or stops at the final group.
        error("Playback cursor advanced beyond the catalog")
    }
}
