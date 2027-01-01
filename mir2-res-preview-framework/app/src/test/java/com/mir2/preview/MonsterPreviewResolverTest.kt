package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonsterPreviewResolverTest {
    @Test
    fun combinesRaceActionAndAppearanceLibraryOffset() {
        val walk = MonsterPreviewResolver.resolve(10, 11, MonsterAction.WALK, 3)!!
        assertEquals("Mon2", walk.libraryName)
        assertEquals(318, walk.frameStart) // Appr 11 offset 230 + MA10 walk start 64 + 3 * stride 8
        assertEquals(6, walk.frameCount)
        assertEquals(120L, walk.frameTimeMs)
        assertEquals(3, walk.directionSlot)
        assertEquals(ActionSource.ORIGINAL_DELPHI_BASELINE, walk.source)

        val race33 = MonsterPreviewResolver.resolve(33, 0, MonsterAction.WALK, 7)!!
        assertEquals("Mon1", race33.libraryName)
        assertEquals(140, race33.frameStart)
        assertEquals(10, race33.frameCount)
    }

    @Test
    fun preservesOriginalDefaultLibraryAndRejectsUnknownRaceOrDirectionSlots() {
        assertNull(MonsterPreviewResolver.resolve(101, 0, MonsterAction.WALK, 0))
        assertNull(MonsterPreviewResolver.resolve(50, 23, MonsterAction.STAND, 0))
        // The source component is preserved symbolically because its filename is not verified.
        val customLibrary = MonsterPreviewResolver.resolve(10, 1000, MonsterAction.WALK, 0)!!
        assertEquals("@g_WMons[101]", customLibrary.libraryName)
        assertEquals(3124, customLibrary.frameStart) // GetOffset(Appr=1000)=3060 + MA10 walk start 64
        assertNull(MonsterPreviewResolver.resolve(10, 11, MonsterAction.WALK, 8))
        assertNull(MonsterPreviewResolver.resolve(10, 11, MonsterAction.CRITICAL, 0))
    }
}
