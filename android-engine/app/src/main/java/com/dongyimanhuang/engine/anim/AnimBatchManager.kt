package com.dongyimanhuang.engine.anim

/** 16 visible definitions plus one adjacent page on either side for prefetch. */
class AnimBatchManager(private val sourceList: List<AnimGroup>) {
    companion object { const val PAGE_SIZE = 16; const val PREFETCH_PAGE_COUNT = 3 }
    var currentPageIndex = 0
        private set

    fun getTotalPageCount(): Int =
        if (sourceList.isEmpty()) 0 else (sourceList.size + PAGE_SIZE - 1) / PAGE_SIZE

    fun getCurrentBatch(): List<AnimGroup> {
        val start = currentPageIndex * PAGE_SIZE
        val end = (start + PAGE_SIZE).coerceAtMost(sourceList.size)
        return if (start >= end) emptyList() else sourceList.subList(start, end)
    }

    /** Current page and up to one neighboring page on each side (maximum 48 defs). */
    fun getPrefetchWindow(): List<AnimGroup> {
        if (sourceList.isEmpty()) return emptyList()
        val first = ((currentPageIndex - 1).coerceAtLeast(0)) * PAGE_SIZE
        val lastExclusive = ((currentPageIndex + 2) * PAGE_SIZE).coerceAtMost(sourceList.size)
        return sourceList.subList(first, lastExclusive)
    }

    fun goPrevPage(): Boolean {
        if (currentPageIndex <= 0) return false
        currentPageIndex--
        return true
    }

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
