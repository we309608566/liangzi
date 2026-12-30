package com.ybmir2.preview.playback

import com.ybmir2.preview.renderer.GLSprite
import java.util.Collections
import java.util.IdentityHashMap

/** The complete explicit frame sequence is part of the cache identity. */
class GroupCacheKey(
    val wilName: String,
    val startRawIdx: Int,
    frameIndices: List<Int> = emptyList(),
    val blendMode: Int = 0,
    val layer: Int = 0,
    val hotspotOffsetX: Int = 0,
    val hotspotOffsetY: Int = 0
) {
    /** Defensively copied so callers cannot mutate a key after it enters the LRU map. */
    val frameIndices: List<Int> = Collections.unmodifiableList(frameIndices.toList())

    override fun equals(other: Any?): Boolean =
        other is GroupCacheKey && wilName == other.wilName &&
            startRawIdx == other.startRawIdx && frameIndices == other.frameIndices &&
            blendMode == other.blendMode && layer == other.layer &&
            hotspotOffsetX == other.hotspotOffsetX && hotspotOffsetY == other.hotspotOffsetY

    override fun hashCode(): Int =
        31 * (31 * (31 * (31 * (31 * wilName.hashCode() + startRawIdx) + frameIndices.hashCode()) + blendMode) + layer) +
            31 * hotspotOffsetX + hotspotOffsetY

    override fun toString(): String = "GroupCacheKey($wilName, $startRawIdx, $frameIndices, blendMode=$blendMode, layer=$layer, hotspotOffset=($hotspotOffsetX,$hotspotOffsetY))"
}

class GroupResourceCache(
    private val budgetBytes: Long = DEFAULT_BUDGET_BYTES,
    private val radius: Int = WINDOW_RADIUS,
    /** Must enqueue GPU deletion on the GL thread; never issue GLES calls here. */
    private val onSpritesEvicted: (List<GLSprite>) -> Unit = {}
) {
    private data class Entry(val groupIndex: Int, val frames: List<GLSprite>)
    private val entries = LinkedHashMap<GroupCacheKey, Entry>(16, 0.75f, true)
    private var centerIndex: Int = 0

    init {
        require(budgetBytes > 0) { "budgetBytes must be positive" }
        require(radius >= 0) { "radius must not be negative" }
    }

    @Synchronized fun moveWindowTo(groupIndex: Int) {
        val before = uniqueSprites()
        centerIndex = groupIndex.coerceAtLeast(0)
        val iterator = entries.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().value.groupIndex !in (centerIndex - radius)..(centerIndex + radius)) iterator.remove()
        }
        notifyReleased(before)
    }

    @Synchronized fun get(key: GroupCacheKey): List<GLSprite>? = entries[key]?.frames

    @Synchronized fun tryPut(groupIndex: Int, key: GroupCacheKey, frames: List<GLSprite>): Boolean {
        if (groupIndex !in (centerIndex - radius)..(centerIndex + radius) || frames.isEmpty()) return false
        val incoming = IdentityHashMap<GLSprite, Boolean>()
        frames.forEach { incoming[it] = true }
        if (incoming.keys.sumOf { it.byteWeight } > budgetBytes) return false

        val before = uniqueSprites()
        entries.remove(key)
        entries[key] = Entry(groupIndex, frames.toList())
        while (memoryBytesInternal() > budgetBytes) {
            val eldest = entries.entries.firstOrNull { it.key != key } ?: break
            entries.remove(eldest.key)
        }
        notifyReleased(before)
        return true
    }

    @Synchronized fun clear() {
        val before = uniqueSprites()
        entries.clear()
        notifyReleased(before)
    }

    @Synchronized fun groupCount(): Int = entries.size
    @Synchronized fun memoryBytes(): Long = memoryBytesInternal()

    private fun memoryBytesInternal(): Long = uniqueSprites().keys.sumOf { it.byteWeight }

    private fun uniqueSprites(): IdentityHashMap<GLSprite, Boolean> {
        val unique = IdentityHashMap<GLSprite, Boolean>()
        entries.values.forEach { entry -> entry.frames.forEach { unique[it] = true } }
        return unique
    }

    private fun notifyReleased(before: IdentityHashMap<GLSprite, Boolean>) {
        val retained = uniqueSprites()
        val released = before.keys.filterNot { retained.containsKey(it) }
        if (released.isNotEmpty()) onSpritesEvicted(released)
    }

    companion object {
        const val DEFAULT_BUDGET_BYTES: Long = 32L * 1024L * 1024L
        const val WINDOW_RADIUS: Int = 2
    }
}
