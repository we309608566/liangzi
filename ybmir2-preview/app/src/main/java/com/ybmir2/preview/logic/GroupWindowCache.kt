package com.ybmir2.preview.logic

/**
 * CPU sprite-bitmap window. The native library's WIX/WIL index table is deliberately
 * outside this cache and remains resident for the lifetime of the opened library.
 */
class GroupWindowCache(
    private val preload: (groupIndex: Int) -> Boolean,
    private val release: (groupIndex: Int) -> Unit
) {
    private val loaded = linkedSetOf<Int>()
    private var groupCount = 0
    var center: Int = -1
        private set

    val loadedGroups: Set<Int> get() = loaded.toSet()

    fun setGroupCount(count: Int) {
        require(count >= 0)
        groupCount = count
        if (center >= count) center = count - 1
        reconcile()
    }

    fun moveTo(newCenter: Int) {
        require(newCenter in 0 until groupCount) { "Action group index out of range: $newCenter" }
        center = newCenter
        reconcile()
    }

    /** Rebuild GPU-backed entries after EGL recreates the GL context. */
    fun invalidate() {
        loaded.clear()
        reconcile()
    }

    fun clear() {
        loaded.toList().forEach(release)
        loaded.clear()
        center = -1
    }

    private fun reconcile() {
        if (center < 0 || groupCount == 0) {
            loaded.toList().forEach(release)
            loaded.clear()
            return
        }
        val desired = ((center - 2)..(center + 2)).filter { it in 0 until groupCount }.toSet()
        (loaded - desired).toList().forEach { index ->
            release(index)
            loaded.remove(index)
        }
        // Keep the center resident first, then the two neighbors on each side.
        val order = listOf(center, center - 1, center + 1, center - 2, center + 2)
        order.filter { it in desired && it !in loaded }.forEach { index ->
            if (preload(index)) loaded.add(index)
        }
    }
}
