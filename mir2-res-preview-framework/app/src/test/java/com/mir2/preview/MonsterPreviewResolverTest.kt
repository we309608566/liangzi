package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonsterPreviewResolverTest {
    @Test
    fun combinesOriginalRaceActionAndGetMonImgAppearanceLibrary() {
        val walk = MonsterPreviewResolver.resolve(10, 30, MonsterAction.WALK, 3)!!
        assertEquals("Mon4", walk.libraryName)
        assertEquals(88, walk.frameStart) // MA10 walk start 64 + direction 3 * stride 8
        assertEquals(6, walk.frameCount)
        assertEquals(120L, walk.frameTimeMs)
        assertEquals(3, walk.directionSlot)
        assertEquals(ActionSource.ORIGINAL_CLIENT_SOURCE, walk.actionSource)
        assertEquals(ActionSource.ORIGINAL_CLIENT_SOURCE, walk.assetSource)

        val race33 = MonsterPreviewResolver.resolve(33, 0, MonsterAction.WALK, 7)!!
        assertEquals("Mon1", race33.libraryName)
        assertEquals(140, race33.frameStart)
        assertEquals(10, race33.frameCount)
    }

    @Test
    fun appliesOriginalDynamicLibraryAndRejectsUnknownRaceOrDirection() {
        val defaultLibrary = MonsterPreviewResolver.resolve(10, 1000, MonsterAction.WALK, 0)!!
        assertEquals("1000", defaultLibrary.libraryName)
        assertEquals("Graphics/Monster/1000.wil", MonsterAssetResolver.resolve(1000).relativeWilPath)
        assertEquals(64, defaultLibrary.frameStart)

        assertNull(MonsterPreviewResolver.resolve(101, 0, MonsterAction.WALK, 0))
        val standardMon2 = MonsterPreviewResolver.resolve(10, 11, MonsterAction.WALK, 0)!!
        assertEquals("Mon2", standardMon2.libraryName)
        assertEquals(294, standardMon2.frameStart) // original GetOffset(11)=230 + MA walk start 64
        assertNull(MonsterPreviewResolver.resolve(10, 30, MonsterAction.WALK, 8))
        assertNull(MonsterPreviewResolver.resolve(10, 30, MonsterAction.CRITICAL, 0))

        val deathPose = MonsterPreviewResolver.resolve(13, 0, MonsterAction.DIE_FINAL, 3)!!
        assertEquals(299, deathPose.frameStart)
        assertEquals(1, deathPose.frameCount)
        assertEquals(120L, deathPose.frameTimeMs)

        // MA10's ActDeath is one frame with ftime=0; show it once as a static skeleton pose.
        val staticSkeleton = MonsterPreviewResolver.resolve(10, 0, MonsterAction.DEATH, 3)!!
        assertEquals(275, staticSkeleton.frameStart)
        assertEquals(1, staticSkeleton.frameCount)
        assertEquals(0L, staticSkeleton.frameTimeMs)
    }
}
