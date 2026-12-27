package com.ybmir2.preview.asset

import kotlin.math.abs

/**
 * A source-index neighborhood bounded by both entry count and retained payload weight.
 * The active center is protected from neighbor eviction while it fits the weight budget.
 */
class FrameWindowCache<T>(
    private val radius: Int = 2,
    private val maxWeight: Long = Long.MAX_VALUE,
    private val weigher: (T) -> Long = { 1L }
) {
    init {
        require(radius >= 0) { "Cache radius cannot be negative" }
        require(maxWeight >= 0L) { "Cache weight limit cannot be negative" }
    }

    private val entries = LinkedHashMap<Int, T>()
    private var activeWindow: IntRange = IntRange.EMPTY
    private var activeCenter: Int = -1
    private var retainedWeight: Long = 0L

    @Synchronized fun moveTo(center: Int, itemCount: Int): IntRange {
        require(itemCount >= 0) { "Item count cannot be negative" }
        if (itemCount == 0) {
            clear()
            return activeWindow
        }
        require(center in 0 until itemCount) { "Center index is outside the item range" }
        activeCenter = center
        activeWindow = (center - radius).coerceAtLeast(0)..(center + radius).coerceAtMost(itemCount - 1)
        val iterator = entries.keys.iterator()
        while (iterator.hasNext()) {
            val index = iterator.next()
            if (index !in activeWindow) {
                retainedWeight -= weightOf(entries[index]!!)
                iterator.remove()
            }
        }
        return activeWindow
    }

    @Synchronized fun put(index: Int, value: T) {
        require(index in activeWindow) { "Index is outside the active cache window" }
        val weight = weightOf(value)
        val previous = entries.remove(index)
        if (previous != null) retainedWeight -= weightOf(previous)

        // An oversized center is still decoded and displayed by the caller, but is not cached.
        if (weight > maxWeight) return

        entries[index] = value
        retainedWeight += weight
        trimToBudget()
    }

    @Synchronized fun get(index: Int): T? = if (index in activeWindow) entries[index] else null
    @Synchronized fun cachedIndices(): Set<Int> = entries.keys.toSet()
    @Synchronized fun currentWeight(): Long = retainedWeight

    @Synchronized fun clear() {
        entries.clear()
        activeWindow = IntRange.EMPTY
        activeCenter = -1
        retainedWeight = 0L
    }

    private fun trimToBudget() {
        if (retainedWeight <= maxWeight) return
        val evictionOrder = entries.keys
            .filter { it != activeCenter }
            .sortedByDescending { abs(it - activeCenter) }
        for (index in evictionOrder) {
            if (retainedWeight <= maxWeight) break
            val removed = entries.remove(index) ?: continue
            retainedWeight -= weightOf(removed)
        }
        // Defensive fallback for a center whose weight changed after insertion.
        if (retainedWeight > maxWeight && activeCenter in entries) {
            val removed = entries.remove(activeCenter)!!
            retainedWeight -= weightOf(removed)
        }
    }

    private fun weightOf(value: T): Long {
        val weight = weigher(value)
        require(weight >= 0L) { "Cache entry weight cannot be negative" }
        return weight
    }
}
