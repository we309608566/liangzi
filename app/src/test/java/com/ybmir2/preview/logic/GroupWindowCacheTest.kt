package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupWindowCacheTest {
    @Test fun keepsCurrentGroupAndTwoNeighborsOnEachSide() {
        val loaded = linkedSetOf<Int>()
        val released = mutableListOf<Int>()
        val cache = GroupWindowCache(
            preload = { loaded.add(it); true },
            release = { loaded.remove(it); released += it }
        )
        cache.setGroupCount(9)
        cache.moveTo(4)

        assertEquals(setOf(2, 3, 4, 5, 6), cache.loadedGroups)
        assertEquals(listOf(4, 3, 5, 2, 6), loaded.toList())
        assertTrue(released.isEmpty())
    }

    @Test fun slidingWindowReleasesOnlyGroupsOutsideNewFiveGroupRange() {
        val loaded = linkedSetOf<Int>()
        val released = mutableListOf<Int>()
        val cache = GroupWindowCache(
            preload = { loaded.add(it); true },
            release = { loaded.remove(it); released += it }
        )
        cache.setGroupCount(9)
        cache.moveTo(4)
        released.clear()

        cache.moveTo(5)
        assertEquals(setOf(3, 4, 5, 6, 7), cache.loadedGroups)
        assertEquals(listOf(2), released)
        assertEquals(listOf(4, 3, 5, 2, 6, 7), loaded.toList())
    }

    @Test fun edgeWindowClampsToAvailableGroups() {
        val loaded = linkedSetOf<Int>()
        val cache = GroupWindowCache({ loaded.add(it); true }, { loaded.remove(it) })
        cache.setGroupCount(3)
        cache.moveTo(0)
        assertEquals(setOf(0, 1, 2), cache.loadedGroups)
    }
}
