package com.ybmir2.preview.playback

import com.ybmir2.preview.renderer.GLSprite
import java.util.IdentityHashMap

data class GroupCacheKey(val wilName: String, val startRawIdx: Int)

class GroupResourceCache(
    private val budgetBytes: Long = DEFAULT_BUDGET_BYTES,
    private val radius: Int = WINDOW_RADIUS,
    /** Must enqueue GPU deletion on the GL thread; never issue GLES calls here. */
    private val onSpritesEvicted: (List<GLSprite>) -> Unit = {}
) {
    private data class Entry(val groupIndex: Int, val frames: List<GLSprite>)

    // Access order makes the least recently used group the first eviction candidate.
    private val entries = LinkedHashMap<GroupCacheKey, Entry>(16, 0.75f, true)
    private var centerIndex: Int = 0

    init {
        require(budgetBytes > 0) { "budgetBytes must be positive" }
        require(radius >= 0) { "radius must not be negative" }
    }

    @Synchronized
    fun moveWindowTo(groupIndex: Int) {
        val before = uniqueSprites()
        centerIndex = groupIndex.coerceAtLeast(0)
        val iterator = entries.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().value.groupIndex !in (centerIndex - radius)..(centerIndex + radius)) {
                iterator.remove()
            }
        }
        notifyReleased(before)
    }

    @Synchronized
    fun get(key: GroupCacheKey): List<GLSprite>? = entries[key]?.frames

    /**
     * Inserts a decoded group and evicts least-recently-used groups if required.
     * Shared GLSprite instances are counted once by identity, not by list occurrence.
     * A rejected replacement leaves the previous entry untouched.
     */
    @Synchronized
    fun tryPut(groupIndex: Int, key: GroupCacheKey, frames: List<GLSprite>): Boolean {
        if (groupIndex !in (centerIndex - radius)..(centerIndex + radius) || frames.isEmpty()) return false

        // Reject only when the incoming group itself cannot fit. Existing groups are
        // eviction candidates, so their combined weight must not block this insertion.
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

    @Synchronized
    fun clear() {
        val before = uniqueSprites()
        entries.clear()
        notifyReleased(before)
    }

    @Synchronized
    fun groupCount(): Int = entries.size

    @Synchronized
    fun memoryBytes(): Long = memoryBytesInternal()

    private fun memoryBytesInternal(): Long = uniqueSprites().keys.sumOf { it.byteWeight }

    private fun uniqueSprites(excluding: GroupCacheKey? = null): IdentityHashMap<GLSprite, Boolean> {
        val unique = IdentityHashMap<GLSprite, Boolean>()
        entries.forEach { (key, entry) ->
            if (key != excluding) entry.frames.forEach { unique[it] = true }
        }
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
