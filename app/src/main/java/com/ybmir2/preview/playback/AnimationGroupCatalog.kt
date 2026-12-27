package com.ybmir2.preview.playback

import java.util.Collections

/**
 * An animation group is an explicit, ordered list of WIL frame indices.
 * No relationship between adjacent WIX entries is inferred here.
 *
 * [frameDurationMs] and [loop] must come from a verified/user-confirmed
 * animation configuration. This model intentionally has no guessed defaults.
 */
data class AnimationGroupDefinition(
    val id: String,
    val frameIndices: List<Int>,
    val frameDurationMs: Long,
    val loop: Boolean
) {
    init {
        require(id.isNotBlank()) { "Animation group id must not be blank" }
        require(frameIndices.isNotEmpty()) { "Animation group must contain frames" }
        require(frameIndices.all { it >= 0 }) { "Frame indices must not be negative" }
        require(frameDurationMs > 0L) { "Frame duration must be positive" }
    }

    val timing: PlaybackGroupTiming
        get() = PlaybackGroupTiming(frameIndices.size, frameDurationMs, loop)
}

/** Immutable validated collection of explicitly-authored animation groups. */
class AnimationGroupCatalog(
    groups: List<AnimationGroupDefinition>,
    frameIndexCount: Int
) {
    val groups: List<AnimationGroupDefinition>

    init {
        require(frameIndexCount > 0) { "Frame index count must be positive" }
        require(groups.isNotEmpty()) { "At least one animation group is required" }
        require(groups.map { it.id }.distinct().size == groups.size) { "Animation group ids must be unique" }
        groups.forEach { group ->
            require(group.frameIndices.all { it in 0 until frameIndexCount }) {
                "Animation group '${group.id}' references a frame outside the opened WIX index"
            }
        }
        this.groups = Collections.unmodifiableList(groups.map { group ->
            group.copy(frameIndices = Collections.unmodifiableList(group.frameIndices.toList()))
        })
    }

    fun timings(): List<PlaybackGroupTiming> = groups.map { it.timing }

    fun frameIndex(groupIndex: Int, localFrameIndex: Int): Int {
        val group = groups.getOrNull(groupIndex) ?: throw IndexOutOfBoundsException("Group $groupIndex")
        return group.frameIndices.getOrNull(localFrameIndex)
            ?: throw IndexOutOfBoundsException("Frame $localFrameIndex in group '${group.id}'")
    }

    fun frameIndicesForGroup(groupIndex: Int): List<Int> =
        groups.getOrNull(groupIndex)?.frameIndices
            ?: throw IndexOutOfBoundsException("Group $groupIndex")
}
