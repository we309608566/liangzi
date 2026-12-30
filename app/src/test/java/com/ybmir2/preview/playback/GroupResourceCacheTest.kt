package com.ybmir2.preview.playback

import com.ybmir2.preview.renderer.GLSprite
import org.junit.Assert.*
import org.junit.Test

class GroupResourceCacheTest {
    private fun sprite(bytes: Int) = GLSprite(ByteArray(bytes), 1, 1, 0, 0, 0)

    @Test fun enforces64MiBBudgetAndKeepsExistingFrameOnReject() {
        val cache = GroupResourceCache(budgetBytes = 10)
        val first = sprite(7)
        assertTrue(cache.tryPut(0, GroupCacheKey("Mon.wil", 0), listOf(first)))
        assertFalse(cache.tryPut(1, GroupCacheKey("Mon.wil", 1), listOf(sprite(4))))
        assertSame(first, cache.get(GroupCacheKey("Mon.wil", 0))?.first())
        assertEquals(7L, cache.memoryBytes())
    }

    @Test fun countsSharedSpritesOnlyOnce() {
        val cache = GroupResourceCache(budgetBytes = 10)
        val shared = sprite(7)
        assertTrue(cache.tryPut(0, GroupCacheKey("Hum.wil", 0), listOf(shared)))
        assertTrue(cache.tryPut(1, GroupCacheKey("Hum.wil", 1), listOf(shared)))
        assertEquals(7L, cache.memoryBytes())
    }

    @Test fun evictsGroupsOutsideFiveGroupWindow() {
        val cache = GroupResourceCache(budgetBytes = 100)
        cache.moveWindowTo(2)
        for (i in 0..4) assertTrue(cache.tryPut(i, GroupCacheKey("Mon.wil", i), listOf(sprite(1))))
        cache.moveWindowTo(4)
        assertNull(cache.get(GroupCacheKey("Mon.wil", 0)))
        assertNotNull(cache.get(GroupCacheKey("Mon.wil", 2)))
        assertEquals(3, cache.groupCount())
    }
    @Test fun sharedSpriteIsReleasedOnlyAfterLastGroupEvictsIt() {
        val released = mutableListOf<GLSprite>()
        val cache = GroupResourceCache(budgetBytes = 100, radius = 1) { released += it }
        val shared = sprite(8)
        assertTrue(cache.tryPut(0, GroupCacheKey("Hum.wil", 0), listOf(shared)))
        assertTrue(cache.tryPut(1, GroupCacheKey("Hum.wil", 1), listOf(shared)))
        cache.moveWindowTo(2)
        assertTrue(released.isEmpty())
        cache.moveWindowTo(3)
        assertEquals(listOf(shared), released)
    }

    @Test fun clearNotifiesForEveryUniqueSpriteOnlyOnce() {
        val released = mutableListOf<GLSprite>()
        val cache = GroupResourceCache(budgetBytes = 100, radius = 2) { released += it }
        val shared = sprite(8)
        val other = sprite(4)
        assertTrue(cache.tryPut(0, GroupCacheKey("Hum.wil", 0), listOf(shared, other)))
        assertTrue(cache.tryPut(1, GroupCacheKey("Hum.wil", 1), listOf(shared)))
        cache.clear()
        assertEquals(2, released.size)
        assertTrue(released.contains(shared))
        assertTrue(released.contains(other))
    }

}
