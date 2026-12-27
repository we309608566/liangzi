package com.ybmir2.preview.cache

/** Five-group window: current group and two neighbors on either side. */
object GroupWindow {
    fun around(current: Int, groupCount: Int): List<Int> {
        if (groupCount <= 0 || current !in 0 until groupCount) return emptyList()
        return (current - 2..current + 2).filter { it in 0 until groupCount }
    }
}
