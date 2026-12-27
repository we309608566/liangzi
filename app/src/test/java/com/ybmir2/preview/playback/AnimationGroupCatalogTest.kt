package com.ybmir2.preview.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AnimationGroupCatalogTest {
    @Test fun preservesExplicitFrameOrderAndTimingWithoutInferringAdjacency() {
        val catalog = AnimationGroupCatalog(
            listOf(
                AnimationGroupDefinition("walk-east", listOf(8, 3, 19), 120, false),
                AnimationGroupDefinition("walk-west", listOf(19, 3, 8), 95, true)
            ),
            frameIndexCount = 30
        )

        assertEquals(listOf(8, 3, 19), catalog.frameIndicesForGroup(0))
        assertEquals(19, catalog.frameIndex(1, 0))
        assertEquals(listOf(PlaybackGroupTiming(3, 120, false), PlaybackGroupTiming(3, 95, true)), catalog.timings())
    }

    @Test fun snapshotsCallerOwnedListsSoCatalogCannotBeMutatedExternally() {
        val frames = mutableListOf(4, 2)
        val definitions = mutableListOf(AnimationGroupDefinition("stable", frames, 80, true))
        val catalog = AnimationGroupCatalog(definitions, frameIndexCount = 5)

        frames[0] = 0
        definitions.clear()

        assertEquals(listOf(4, 2), catalog.frameIndicesForGroup(0))
        assertEquals(4, catalog.frameIndex(0, 0))
    }

    @Test fun permitsSharedFrameReferencesAcrossGroups() {
        val catalog = AnimationGroupCatalog(
            listOf(
                AnimationGroupDefinition("a", listOf(2, 7), 100, true),
                AnimationGroupDefinition("b", listOf(7, 11), 100, false)
            ),
            frameIndexCount = 12
        )
        assertEquals(7, catalog.frameIndex(1, 0))
    }

    @Test fun rejectsOutOfRangeFrameReferences() {
        assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupCatalog(
                listOf(AnimationGroupDefinition("bad", listOf(0, 4), 100, true)),
                frameIndexCount = 4
            )
        }
    }

    @Test fun rejectsDuplicateIdsAndInvalidTimingOrIndices() {
        assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupCatalog(
                listOf(
                    AnimationGroupDefinition("same", listOf(0), 100, true),
                    AnimationGroupDefinition("same", listOf(1), 100, true)
                ), 2
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupDefinition("bad", listOf(0), 0, true)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupDefinition("bad", listOf(-1), 100, true)
        }
    }
}
