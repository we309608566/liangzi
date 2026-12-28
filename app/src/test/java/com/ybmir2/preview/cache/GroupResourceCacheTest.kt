package com.ybmir2.preview.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class GroupResourceCacheTest {
    @Test fun sharesResourcesAcrossGroupsAndCountsReferences() {
        val acquired = mutableListOf<String>()
        val released = mutableListOf<String>()
        val cache = GroupResourceCache<String, String>(
            acquire = { acquired += it; "resource-$it" },
            release = { released += it }
        )

        cache.moveTo(1, 3) { group ->
            when (group) {
                0 -> listOf("a", "b")
                1 -> listOf("b", "c")
                else -> listOf("c", "d")
            }
        }

        assertEquals(listOf("a", "b", "c", "d"), acquired)
        assertEquals(2, cache.referenceCount("b"))
        assertEquals(2, cache.referenceCount("c"))
        assertEquals("resource-b", cache.get("b"))
        assertEquals(emptyList<String>(), released)
        cache.close()
    }

    @Test fun releasesSharedResourceOnlyAfterLastReferencingGroupLeaves() {
        val released = mutableListOf<String>()
        val cache = GroupResourceCache<String, String>(
            acquire = { "resource-$it" },
            release = { released += it }
        )
        val keys: (Int) -> Iterable<String> = { group ->
            when (group) {
                0 -> listOf("shared", "left")
                1 -> listOf("shared", "middle")
                2 -> listOf("shared", "right")
                else -> listOf("other-$group")
            }
        }

        cache.moveTo(0, 6, keys)
        assertEquals(3, cache.referenceCount("shared"))
        cache.moveTo(4, 6, keys)
        assertEquals(1, cache.referenceCount("shared"))
        assertEquals(listOf("resource-left", "resource-middle"), released)
        cache.moveTo(5, 6, keys)
        assertEquals(0, cache.referenceCount("shared"))
        assertEquals(listOf("resource-left", "resource-middle", "resource-shared", "resource-right"), released)
    }

    @Test fun failedAcquireKeepsPreviousWindowAndReleasesPartialLoads() {
        val released = mutableListOf<String>()
        val cache = GroupResourceCache<String, String>(
            acquire = {
                if (it == "bad") error("decode failed")
                "resource-$it"
            },
            release = { released += it }
        )
        cache.moveTo(0, 3) { listOf("stable-$it") }
        val oldKeys = cache.cachedKeys()

        assertThrows(IllegalStateException::class.java) {
            cache.moveTo(2, 6) { group ->
                if (group == 4) listOf("bad") else listOf("new-$group")
            }
        }

        assertEquals(oldKeys, cache.cachedKeys())
        assertEquals(setOf(0, 1, 2), cache.cachedGroups())
        assertEquals(listOf("resource-new-0", "resource-new-1", "resource-new-2", "resource-new-3"), released)
        assertNotNull(cache.get("stable-0"))
    }

    @Test fun failedAcquireRollsBackWhenErrorIsThrown() {
        val released = mutableListOf<String>()
        val cache = GroupResourceCache<String, String>(
            acquire = {
                if (it == "fatal") throw AssertionError("decode failed fatally")
                "resource-$it"
            },
            release = { released += it }
        )
        cache.moveTo(0, 3) { listOf("stable-$it") }
        val oldKeys = cache.cachedKeys()

        org.junit.Assert.assertThrows(AssertionError::class.java) {
            cache.moveTo(2, 6) { group ->
                if (group == 4) listOf("fatal") else listOf("temporary-$group")
            }
        }

        assertEquals(oldKeys, cache.cachedKeys())
        assertEquals(setOf(0, 1, 2), cache.cachedGroups())
        assertEquals(
            listOf("resource-temporary-0", "resource-temporary-1", "resource-temporary-2", "resource-temporary-3"),
            released
        )
    }

    @Test fun rollbackDoesNotMaskAcquireFailureWhenReleaseThrowsSameInstance() {
        val sharedFailure = AssertionError("shared failure")
        val attempted = mutableListOf<String>()
        val cache = GroupResourceCache<String, String>(
            acquire = {
                if (it == "bad") throw sharedFailure
                "resource-$it"
            },
            release = {
                attempted += it
                throw sharedFailure
            }
        )

        val thrown = org.junit.Assert.assertThrows(AssertionError::class.java) {
            cache.moveTo(2, 6) { group ->
                if (group == 4) listOf("bad") else listOf("temporary-$group")
            }
        }

        assertEquals(true, thrown === sharedFailure)
        assertEquals(listOf("resource-temporary-0", "resource-temporary-1", "resource-temporary-2", "resource-temporary-3"), attempted)
        assertEquals(emptySet<String>(), cache.cachedKeys())
        assertEquals(emptySet<Int>(), cache.cachedGroups())
    }

    @Test fun weightBudgetCountsSharedKeysOnceAndAcceptsExactBoundary() {
        val cache = GroupResourceCache<String, String>(
            acquire = { "value-$it" },
            release = {},
            maxWeight = 8L,
            weigher = { 4L }
        )

        cache.moveTo(1, 3) { group ->
            when (group) {
                0 -> listOf("a", "shared")
                1 -> listOf("shared", "b")
                else -> listOf("b", "c")
            }
        }

        // Four unique keys, although shared and b occur in multiple groups.
        assertEquals(4, cache.cachedKeys().size)
        assertEquals(16L, cache.currentWeight())
        cache.close()
    }

    @Test fun weightBudgetFailureRollsBackOnlyNewResources() {
        val released = mutableListOf<String>()
        val cache = GroupResourceCache<String, String>(
            acquire = { "value-$it" },
            release = { released += it },
            maxWeight = 12L,
            weigher = { 4L }
        )
        cache.moveTo(0, 5) { listOf("stable-$it") }
        val oldKeys = cache.cachedKeys()
        val oldGroups = cache.cachedGroups()

        assertThrows(CacheBudgetExceededException::class.java) {
            cache.moveTo(2, 5) { group ->\n                if (group <= 2) listOf("stable-$group") else listOf("next-$group")\n            }
        }

        assertEquals(oldKeys, cache.cachedKeys())
        assertEquals(oldGroups, cache.cachedGroups())
        assertEquals(12L, cache.currentWeight())
        assertEquals(listOf("value-next-3"), released)
    }

    @Test fun invalidWeightReleasesTheJustAcquiredValueAndRollsBackPriorLoads() {
        val released = mutableListOf<String>()
        val cache = GroupResourceCache<String, String>(
            acquire = { "value-$it" },
            release = { released += it },
            maxWeight = 100L,
            weigher = { if (it.endsWith("bad")) -1L else 1L }
        )

        assertThrows(IllegalArgumentException::class.java) {
            cache.moveTo(2, 5) { group ->
                if (group == 4) listOf("bad") else listOf("ok-$group")
            }
        }

        assertEquals(
            listOf("value-ok-0", "value-ok-1", "value-ok-2", "value-ok-3", "value-bad"),
            released
        )
        assertEquals(emptySet<String>(), cache.cachedKeys())
        assertEquals(0L, cache.currentWeight())
    }

    @Test fun closeAttemptsAllReleasesWhenCallbacksThrowSameFailureInstance() {
        val attempted = mutableListOf<String>()
        val sharedFailure = IllegalStateException("release failed")
        val cache = GroupResourceCache<String, String>(
            acquire = { "resource-$it" },
            release = {
                attempted += it
                throw sharedFailure
            }
        )
        cache.moveTo(1, 3) { listOf("key-$it") }

        val thrown = assertThrows(IllegalStateException::class.java) {
            cache.close()
        }

        assertEquals(true, thrown === sharedFailure)
        assertEquals(listOf("resource-key-0", "resource-key-1", "resource-key-2"), attempted)
        assertEquals(emptySet<String>(), cache.cachedKeys())
    }

    @Test fun closeReleasesEachCachedResourceExactlyOnceAndIsIdempotent() {
        val released = mutableListOf<String>()
        val cache = GroupResourceCache<String, String>(
            acquire = { "resource-$it" },
            release = { released += it }
        )
        cache.moveTo(1, 3) { listOf("shared-$it") }

        cache.close()
        cache.close()

        assertEquals(listOf("resource-shared-0", "resource-shared-1", "resource-shared-2"), released)
        assertEquals(emptySet<String>(), cache.cachedKeys())
        assertNull(cache.get("shared-1"))
        assertThrows(IllegalStateException::class.java) {
            cache.moveTo(0, 1) { emptyList() }
        }
    }
}
