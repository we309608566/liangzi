package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ByteBudgetLruCacheTest {
    @Test
    fun evictsLeastRecentlyUsedEntriesUntilWithinByteBudget() {
        val evicted = mutableListOf<String>()
        val cache = ByteBudgetLruCache<String, Pair<String, Long>>(
            maxBytes = 10L,
            weightOf = { it.second },
            onEvict = { evicted += it.first }
        )
        assertTrue(cache.put("a", "a" to 4L))
        assertTrue(cache.put("b", "b" to 4L))
        assertEquals("a", cache.get("a")?.first) // b becomes least recently used
        assertTrue(cache.put("c", "c" to 4L))
        assertEquals(8L, cache.bytesUsed())
        assertEquals(2, cache.size())
        assertEquals(listOf("b"), evicted)
        cache.close()
        assertEquals(listOf("b", "a", "c"), evicted)
        assertEquals(0L, cache.bytesUsed())
    }

    @Test
    fun oversizedEntryIsNotRetained() {
        val evicted = mutableListOf<String>()
        val cache = ByteBudgetLruCache<String, Pair<String, Long>>(
            maxBytes = 8L,
            weightOf = { it.second },
            onEvict = { evicted += it.first }
        )
        assertFalse(cache.put("large", "large" to 9L))
        assertEquals(0, cache.size())
        assertEquals(0L, cache.bytesUsed())
        assertTrue(evicted.isEmpty())
    }

    @Test
    fun replacingKeyUpdatesItsWeightAndReleasesOldEntry() {
        val evicted = mutableListOf<String>()
        val cache = ByteBudgetLruCache<String, Pair<String, Long>>(
            maxBytes = 10L,
            weightOf = { it.second },
            onEvict = { evicted += it.first }
        )
        cache.put("same", "old" to 6L)
        cache.put("same", "new" to 3L)
        assertEquals(3L, cache.bytesUsed())
        assertEquals("new", cache.get("same")?.first)
        assertEquals(listOf("old"), evicted)
    }
    @Test
    fun decodedFrameCacheUsesThirtyTwoMiBDefaultBudget() {
        assertEquals(32L * 1024L * 1024L, BitmapFrameCache.DEFAULT_MAX_BYTES)
    }

}
