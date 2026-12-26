package com.dongyimanhuang.engine.anim

class AnimBatchManager(private val sourceList: List<AnimGroup>) {
    companion object { const val PAGE_SIZE = 16 }
    var currentPageIndex = 0
        private set

    fun getTotalPageCount(): Int =
        if (sourceList.isEmpty()) 0 else (sourceList.size + PAGE_SIZE - 1) / PAGE_SIZE

    fun getCurrentBatch(): List<AnimGroup> {
        val start = currentPageIndex * PAGE_SIZE
        val end = (start + PAGE_SIZE).coerceAtMost(sourceList.size)
        return if (start >= end) emptyList() else sourceList.subList(start, end)
    }

    fun goPrevPage(): Boolean {
        if (currentPageIndex <= 0) return false
        currentPageIndex--
        return true
    }

    // Manual navigation stops at the final page; automatic paging wraps separately.
    fun goNextPage(): Boolean {
        val pageCount = getTotalPageCount()
        if (currentPageIndex >= pageCount - 1) return false
        currentPageIndex++
        return true
    }

    fun goNextPageAuto(): Boolean {
        val pageCount = getTotalPageCount()
        if (pageCount <= 1) return false
        currentPageIndex = (currentPageIndex + 1) % pageCount
        return true
    }
}
