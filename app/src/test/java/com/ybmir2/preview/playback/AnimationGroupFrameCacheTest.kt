package com.ybmir2.preview.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationGroupFrameCacheTest {
    @Test fun preparesFiveGroupWindowAndSharesDecodedFrames() {
        val acquired = mutableListOf<Int>()
        val released = mutableListOf<Int>()
        val catalog = AnimationGroupCatalog(
            (0..6).map { group ->
                AnimationGroupDefinition("g$group", listOf(group, group + 1), 100, true)
            },
            frameIndexCount = 8
        )
        val cache = AnimationGroupFrameCache(
            catalog,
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

    @Test fun releaseFailureDoesNotCorruptTheCommittedWindow() {
        val released = mutableListOf<Int>()
        val catalog = AnimationGroupCatalog(
            (0..6).map { group ->
                AnimationGroupDefinition("g$group", listOf(group, group + 1), 100, true)
            },
            frameIndexCount = 8
        )
        val cache = AnimationGroupFrameCache(
            catalog,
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
        assertEquals("frame-5", cache.frame(4, 0))
        assertTrue(released.contains(0))
        assertTrue(released.contains(1))
        cache.close()
    }

    @Test fun closeReleasesEveryDecodedFrameOnce() {
        val released = mutableListOf<Int>()
        val catalog = AnimationGroupCatalog(
            listOf(AnimationGroupDefinition("only", listOf(4, 2, 4), 100, true)),
            frameIndexCount = 5
        )
        val cache = AnimationGroupFrameCache(
            catalog,
            acquireFrame = { "frame-$it" },
            releaseFrame = { released += it.removePrefix("frame-").toInt() }
        )
        cache.prepareGroup(0)
        cache.close()
        cache.close()
        assertEquals(listOf(4, 2), released)
    }
}
