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

    private val entries = LinkedHashMap<GroupCacheKey, Entry>()
    private var centerIndex: Int = 0

    @Synchronized
    fun moveWindowTo(groupIndex: Int) {
        val before = uniqueSprites()
        centerIndex = groupIndex.coerceAtLeast(0)
        val iterator = entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next().value
            if (entry.groupIndex !in (centerIndex - radius)..(centerIndex + radius)) {
                iterator.remove()
            }
        }
        notifyReleased(before)
    }

    @Synchronized
    fun get(key: GroupCacheKey): List<GLSprite>? = entries[key]?.frames

    @Synchronized
    fun tryPut(groupIndex: Int, key: GroupCacheKey, frames: List<GLSprite>): Boolean {
        if (groupIndex !in (centerIndex - radius)..(centerIndex + radius)) return false
        if (entries.containsKey(key)) return true
        val candidate = IdentityHashMap<GLSprite, Boolean>()
        entries.values.forEach { entry -> entry.frames.forEach { candidate[it] = true } }
        frames.forEach { candidate[it] = true }
        val total = candidate.keys.sumOf { it.byteWeight }
        if (total > budgetBytes) return false
        entries[key] = Entry(groupIndex, frames.toList())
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
    fun memoryBytes(): Long = uniqueSprites().keys.sumOf { it.byteWeight }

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
        const val DEFAULT_BUDGET_BYTES: Long = 64L * 1024L * 1024L
        const val WINDOW_RADIUS: Int = 2
    }
}
