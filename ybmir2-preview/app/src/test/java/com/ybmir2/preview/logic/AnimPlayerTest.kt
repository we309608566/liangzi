package com.ybmir2.preview.logic

import org.junit.Assert.*
import org.junit.Test

class AnimPlayerTest {
    @Test fun advancesOnlyAfterFrameDuration() {
        val p = AnimPlayer()
        p.select(AnimPlayer.Group("test", listOf(10, 11, 12), 100, false))
        p.tick(1_000_000_000L)
        assertEquals(0, p.tick(1_099_000_000L))
        assertEquals(1, p.tick(1_100_000_000L))
        assertEquals(11, p.sourceFrameIndex)
    }

    @Test fun speedAndLoopAreAppliedToElapsedTime() {
        val p = AnimPlayer()
        p.speed = 2.0f
        p.select(AnimPlayer.Group("test", listOf(4, 5), 100, true))
        p.tick(1_000_000_000L)
        assertEquals(1, p.tick(1_050_000_000L))
        assertEquals(0, p.tick(1_100_000_000L))
        assertEquals(4, p.sourceFrameIndex)
    }

    @Test fun invalidatedWindowReloadsAfterGlContextRecreation() {
        var preloadCalls = 0
        val cache = GroupWindowCache(
            preload = { preloadCalls++; true },
            release = {}
        )
        cache.setGroupCount(8)
        cache.moveTo(3)
        assertEquals(5, preloadCalls)
        cache.invalidate()
        assertEquals(10, preloadCalls)
        assertEquals(setOf(1, 2, 3, 4, 5), cache.loadedGroups)
    }

    @Test fun nonLoopingGroupStopsOnLastFrameAndAutoNextFiresOnce() {
        var nextCount = 0
        val p = AnimPlayer { nextCount++ }
        p.autoNext = true
        p.select(AnimPlayer.Group("test", listOf(7, 8), 50, false))
        p.tick(1_000_000_000L)
        p.tick(1_050_000_000L)
        p.tick(1_100_000_000L)
        p.tick(1_200_000_000L)
        assertEquals(1, p.framePosition)
        assertEquals(1, nextCount)
        assertFalse(p.isPlaying)
    }

    @Test fun windowRetainsOnlyCenterAndTwoNeighbors() {
        val preloaded = mutableSetOf<Int>()
        val released = mutableListOf<Int>()
        val cache = GroupWindowCache(
            preload = { preloaded.add(it); true },
            release = { preloaded.remove(it); released.add(it) }
        )
        cache.setGroupCount(10)
        cache.moveTo(4)
        assertEquals(setOf(2, 3, 4, 5, 6), cache.loadedGroups)
        cache.moveTo(7)
        assertEquals(setOf(5, 6, 7, 8, 9), cache.loadedGroups)
        assertTrue(released.containsAll(listOf(2, 3, 4)))
    }
}
