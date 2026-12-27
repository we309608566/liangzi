package com.ybmir2.preview.asset

/** Bounded neighborhood retaining the center and up to two source entries on each side. */
class FrameWindowCache<T>(private val radius: Int = 2) {
    init { require(radius >= 0) { "Cache radius cannot be negative" } }
    private val entries = LinkedHashMap<Int, T>()
    private var activeWindow: IntRange = IntRange.EMPTY

    @Synchronized fun moveTo(center: Int, itemCount: Int): IntRange {
        require(itemCount >= 0) { "Item count cannot be negative" }
        if (itemCount == 0) {
            activeWindow = IntRange.EMPTY
            entries.clear()
            return activeWindow
        }
        require(center in 0 until itemCount) { "Center index is outside the item range" }
        activeWindow = (center - radius).coerceAtLeast(0)..(center + radius).coerceAtMost(itemCount - 1)
        val iterator = entries.keys.iterator()
        while (iterator.hasNext()) if (iterator.next() !in activeWindow) iterator.remove()
        return activeWindow
    }

    @Synchronized fun put(index: Int, value: T) {
        require(index in activeWindow) { "Index is outside the active cache window" }
        entries[index] = value
    }
    @Synchronized fun get(index: Int): T? = if (index in activeWindow) entries[index] else null
    @Synchronized fun cachedIndices(): Set<Int> = entries.keys.toSet()
    @Synchronized fun clear() {
        entries.clear()
        activeWindow = IntRange.EMPTY
    }
}
