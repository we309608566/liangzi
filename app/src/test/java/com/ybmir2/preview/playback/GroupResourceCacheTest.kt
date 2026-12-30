package com.ybmir2.preview.playback

import com.ybmir2.preview.renderer.GLSprite
import org.junit.Assert.*
import org.junit.Test

class GroupResourceCacheTest {
    private fun sprite(bytes: Int) = GLSprite(ByteArray(bytes), 1, 1, 0, 0, 0)

    @Test fun distinctExplicitFrameListsDoNotAliasEvenWithSameFirstFrame() {
        val cache = GroupResourceCache(budgetBytes = 100)
        val first = sprite(4)
        val second = sprite(5)
        val keyA = GroupCacheKey("Hum.wil", 12, listOf(12, 20, 25))
        val keyB = GroupCacheKey("Hum.wil", 12, listOf(12, 31, 44))
        assertTrue(cache.tryPut(0, keyA, listOf(first)))
        assertTrue(cache.tryPut(1, keyB, listOf(second)))
        assertSame(first, cache.get(keyA)?.single())
        assertSame(second, cache.get(keyB)?.single())
        assertEquals(9L, cache.memoryBytes())
    }

    @Test fun differentBlendModesHaveDistinctCacheIdentity() {
        val cache = GroupResourceCache(budgetBytes = 100)
        val normal = sprite(4)
        val additive = sprite(5)
        val normalKey = GroupCacheKey("Hum.wil", 12, listOf(12, 20), blendMode = 0)
        val additiveKey = GroupCacheKey("Hum.wil", 12, listOf(12, 20), blendMode = 1)
        assertTrue(cache.tryPut(0, normalKey, listOf(normal)))
        assertTrue(cache.tryPut(0, additiveKey, listOf(additive)))
        assertSame(normal, cache.get(normalKey)?.single())
        assertSame(additive, cache.get(additiveKey)?.single())
        assertEquals(9L, cache.memoryBytes())
    }

    @Test fun cacheKeyCopiesFrameIndicesToProtectMapIdentity() {
        val mutableFrames = mutableListOf(12, 20, 25)
        val key = GroupCacheKey("Hum.wil", 12, mutableFrames)
        val cache = GroupResourceCache(budgetBytes = 100)
        val frame = sprite(4)
        assertTrue(cache.tryPut(0, key, listOf(frame)))
        mutableFrames[1] = 999
        assertSame(frame, cache.get(GroupCacheKey("Hum.wil", 12, listOf(12, 20, 25)))?.single())
    }

    @Test fun defaultBudgetIs32MiB() {
        assertEquals(32L * 1024L * 1024L, GroupResourceCache.DEFAULT_BUDGET_BYTES)
    }

    @Test fun enforcesBudgetAndKeepsExistingFrameOnOversizedReject() {
        val cache = GroupResourceCache(budgetBytes = 10)
        val first = sprite(7)
        assertTrue(cache.tryPut(0, GroupCacheKey("Mon.wil", 0), listOf(first)))
        assertFalse(cache.tryPut(1, GroupCacheKey("Mon.wil", 1), listOf(sprite(11))))
        assertSame(first, cache.get(GroupCacheKey("Mon.wil", 0))?.first())
        assertEquals(7L, cache.memoryBytes())
    }

    @Test fun evictsLeastRecentlyUsedGroupToStayWithinBudget() {
        val released = mutableListOf<GLSprite>()
        val cache = GroupResourceCache(budgetBytes = 10, radius = 2) { released += it }
        val first = sprite(4)
        val second = sprite(6)
        val third = sprite(6)
        assertTrue(cache.tryPut(0, GroupCacheKey("Mon.wil", 0), listOf(first)))
        assertTrue(cache.tryPut(1, GroupCacheKey("Mon.wil", 1), listOf(second)))
        assertNotNull(cache.get(GroupCacheKey("Mon.wil", 0))) // refresh group 0
        assertTrue(cache.tryPut(2, GroupCacheKey("Mon.wil", 2), listOf(third)))
        assertNull(cache.get(GroupCacheKey("Mon.wil", 1)))
        assertNotNull(cache.get(GroupCacheKey("Mon.wil", 0)))
        assertEquals(10L, cache.memoryBytes())
        assertTrue(released.contains(second))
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
