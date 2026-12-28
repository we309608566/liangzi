package com.ybmir2.preview.playback

import com.ybmir2.preview.cache.CacheBudgetExceededException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationGroupFrameCacheTest {
    private fun catalog(groupCount: Int = 7): AnimationGroupCatalog =
        AnimationGroupCatalog(
            (0 until groupCount).map { group ->
                AnimationGroupDefinition("g$group", listOf(group, group + 1), 100, true)
            },
            frameIndexCount = groupCount + 1
        )

    private fun oneFramePerGroupCatalog(groupCount: Int): AnimationGroupCatalog =
        AnimationGroupCatalog(
            (0 until groupCount).map { group ->
                AnimationGroupDefinition("g$group", listOf(group), 100, true)
            },
            frameIndexCount = groupCount
        )

    @Test fun preparesFiveGroupWindowAndSharesDecodedFrames() {
        val acquired = mutableListOf<Int>()
        val released = mutableListOf<Int>()
        val cache = AnimationGroupFrameCache(
            catalog(),
            acquireFrame = { acquired += it; "frame-$it" },
            releaseFrame = { released += it.removePrefix("frame-").toInt() }
        )

        assertEquals(listOf(0, 1, 2, 3, 4), cache.prepareGroup(2))
        assertEquals(setOf(0, 1, 2, 3, 4), cache.cachedGroups())
        assertEquals(2, cache.referenceCount(2))
        assertEquals("frame-2", cache.frame(1, 1))
        assertEquals(listOf(0, 1, 2, 3, 4, 5), acquired.distinct())

        cache.prepareGroup(5)
        assertEquals(setOf(3, 4, 5, 6), cache.cachedGroups())
        assertTrue(released.contains(0))
        assertTrue(released.contains(1))
        cache.close()
    }

    @Test fun rgbaWeightIsCountedOnceForFramesSharedByGroups() {
        val acquired = mutableListOf<Int>()
        val cache = AnimationGroupFrameCache(
            catalog(),
            acquireFrame = { acquired += it; it },
            releaseFrame = {},
            maxCachedWeightBytes = 24L,
            frameWeightBytes = { 4L }
        )

        cache.prepareGroup(2)
        // Five groups contain six unique frame indices, not ten group references.
        assertEquals(6, acquired.size)
        assertEquals(24L, cache.currentWeightBytes())
        assertEquals(24L, cache.memoryBudgetBytes())
        cache.close()
    }

    @Test fun budgetBoundaryIsAcceptedExactly() {
        val cache = AnimationGroupFrameCache(
            catalog(),
            acquireFrame = { it },
            releaseFrame = {},
            maxCachedWeightBytes = 24L,
            frameWeightBytes = { 4L }
        )

        cache.prepareGroup(2)
        assertEquals(setOf(0, 1, 2, 3, 4), cache.cachedGroups())
        assertEquals(24L, cache.currentWeightBytes())
    }

    @Test fun overBudgetWindowRollsBackNewFramesAndPreservesPreviousWindow() {
        val released = mutableListOf<Int>()
        val cache = AnimationGroupFrameCache(
            oneFramePerGroupCatalog(groupCount = 5),
            acquireFrame = { it },
            releaseFrame = { released += it },
            maxCachedWeightBytes = 12L,
            frameWeightBytes = { 4L }
        )

        cache.prepareGroup(0)
        val oldKeys = cache.cachedKeys()
        val oldGroups = cache.cachedGroups()
        assertEquals(12L, cache.currentWeightBytes())

        try {
            cache.prepareGroup(2)
            throw AssertionError("Expected animation cache budget rejection")
        } catch (expected: CacheBudgetExceededException) {
            assertTrue(expected.message!!.contains("budget"))
        }

        assertEquals(oldKeys, cache.cachedKeys())
        assertEquals(oldGroups, cache.cachedGroups())
        assertEquals(12L, cache.currentWeightBytes())
        assertEquals(listOf(3), released)
        assertEquals(1, cache.referenceCount(2))
    }

    @Test fun rejectedPreloadFallsBackToUncachedRequestedFrameWithoutEvictingOldWindow() {
        val released = mutableListOf<Int>()
        val decoded = mutableListOf<Int>()
        val cache = AnimationGroupFrameCache(
            oneFramePerGroupCatalog(groupCount = 5),
            acquireFrame = { decoded += it; it },
            releaseFrame = { released += it },
            maxCachedWeightBytes = 12L,
            frameWeightBytes = { 4L }
        )

        cache.prepareGroup(0)
        val oldKeys = cache.cachedKeys()

        // Group 3 is outside the previous window. Its shifted five-group target is too large.
        assertEquals(3, cache.frame(3, 0))
        assertEquals(3, cache.frame(3, 0))
        assertEquals(oldKeys, cache.cachedKeys())
        assertEquals(setOf(0, 1, 2), cache.cachedGroups())
        assertEquals(12L, cache.currentWeightBytes())
        // New preload entries 3 and 4 were rolled back; frame 3 was then decoded once
        // as a transient request and was not inserted into the old cache.
        assertEquals(listOf(0, 1, 2, 3, 4, 3, 3), decoded)
        assertEquals(listOf(3, 4), released)
        assertFalse(3 in cache.cachedKeys())
    }

    @Test fun selectingAdjacentCachedGroupRecentersTheFiveGroupWindow() {
        val cache = AnimationGroupFrameCache(
            catalog(),
            acquireFrame = { it },
            releaseFrame = {},
            maxCachedWeightBytes = 1024L,
            frameWeightBytes = { 4L }
        )

        cache.prepareGroup(0)
        assertEquals(setOf(0, 1, 2), cache.cachedGroups())
        assertEquals(1, cache.frame(1, 0))
        // Group 1 was already in the old window, but its new center needs group 3.
        assertEquals(setOf(0, 1, 2, 3), cache.cachedGroups())
        assertTrue(4 in cache.cachedKeys())
        cache.close()
    }

    @Test fun failedRecenteringUsesAlreadyCachedRequestedFrameWithoutDuplicateDecode() {
        val acquired = mutableListOf<Int>()
        val cache = AnimationGroupFrameCache(
            oneFramePerGroupCatalog(groupCount = 5),
            acquireFrame = { acquired += it; it },
            releaseFrame = {},
            maxCachedWeightBytes = 12L,
            frameWeightBytes = { 4L }
        )

        cache.prepareGroup(0)
        // Group 1 is cached, but centering on it would require four entries.
        assertEquals(1, cache.frame(1, 0))
        // The fourth candidate is attempted, then rolled back when the
        // four-frame window exceeds the 12-byte budget.
        assertEquals(listOf(0, 1, 2, 3), acquired)
        assertEquals(setOf(0, 1, 2), cache.cachedGroups())
        assertEquals(12L, cache.currentWeightBytes())

        // The rejected group is remembered; another playback tick reuses the
        // still-cached requested frame without retrying the whole window.
        assertEquals(1, cache.frame(1, 0))
        assertEquals(listOf(0, 1, 2, 3), acquired)
        assertEquals(12L, cache.currentWeightBytes())
        cache.close()
    }

    @Test fun movingWindowReleasesOnlyFramesNoLongerReferencedByTargetGroups() {
        val released = mutableListOf<Int>()
        val cache = AnimationGroupFrameCache(
            catalog(),
            acquireFrame = { it },
            releaseFrame = { released += it },
            maxCachedWeightBytes = 1024L,
            frameWeightBytes = { 4L }
        )

        cache.prepareGroup(2)
        cache.prepareGroup(5)
        assertEquals(setOf(3, 4, 5, 6), cache.cachedGroups())
        assertTrue(released.contains(0))
        assertTrue(released.contains(1))
        assertFalse(2 in cache.cachedKeys())
        assertEquals(5L * 4L, cache.currentWeightBytes())
    }

    @Test fun releaseFailureDoesNotCorruptTheCommittedWindow() {
        val released = mutableListOf<Int>()
        val cache = AnimationGroupFrameCache(
            catalog(),
            acquireFrame = { "frame-$it" },
            releaseFrame = {
                val index = it.removePrefix("frame-").toInt()
                released += index
                if (index == 0) error("simulated release failure")
            }
        )

        cache.prepareGroup(2)
        try {
            cache.prepareGroup(5)
            throw AssertionError("Expected release callback failure")
        } catch (expected: IllegalStateException) {
            assertEquals("simulated release failure", expected.message)
        }
        assertEquals(setOf(3, 4, 5, 6), cache.cachedGroups())
        assertEquals("frame-4", cache.frame(4, 0))
        assertTrue(released.contains(0))
        assertTrue(released.contains(1))
        cache.close()
    }

    @Test fun closeReleasesEveryDecodedFrameOnce() {
        val released = mutableListOf<Int>()
        val cache = AnimationGroupFrameCache(
            AnimationGroupCatalog(
                listOf(AnimationGroupDefinition("only", listOf(4, 2, 4), 100, true)),
                frameIndexCount = 5
            ),
            acquireFrame = { "frame-$it" },
            releaseFrame = { released += it.removePrefix("frame-").toInt() }
        )
        cache.prepareGroup(0)
        cache.close()
        cache.close()
        assertEquals(listOf(4, 2), released)
    }
}
