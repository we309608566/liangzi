package com.ybmir2.preview.asset

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class FrameWindowCacheTest {
    @Test fun createsFiveEntryWindowAroundMiddle() {
        assertEquals(8..12, FrameWindowCache<String>().moveTo(10, 30))
    }
    @Test fun clipsWindowAtBothEnds() {
        val cache = FrameWindowCache<Int>()
        assertEquals(0..2, cache.moveTo(0, 20))
        assertEquals(17..19, cache.moveTo(19, 20))
    }
    @Test fun evictsEntriesOutsideMovingWindow() {
        val cache = FrameWindowCache<String>()
        cache.moveTo(10, 30)
        (8..12).forEach { cache.put(it, "frame-$it") }
        cache.moveTo(12, 30)
        assertEquals(setOf(10, 11, 12), cache.cachedIndices())
        assertNull(cache.get(8))
        assertEquals("frame-12", cache.get(12))
    }
    @Test fun rejectsInvalidWritesAndCenters() {
        val cache = FrameWindowCache<Int>()
        cache.moveTo(3, 10)
        assertThrows(IllegalArgumentException::class.java) { cache.put(8, 8) }
        assertThrows(IllegalArgumentException::class.java) { cache.moveTo(10, 10) }
    }
    @Test fun clearsWhenCollectionIsEmpty() {
        val cache = FrameWindowCache<Int>()
        cache.moveTo(0, 2)
        cache.put(0, 7)
        assertEquals(IntRange.EMPTY, cache.moveTo(0, 0))
        assertEquals(emptySet<Int>(), cache.cachedIndices())
    }
}
