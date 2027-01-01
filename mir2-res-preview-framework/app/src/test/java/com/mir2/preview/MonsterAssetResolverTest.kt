package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonsterAssetResolverTest {
    @Test
    fun resolvesOriginalMonLibraryNamesFromAppearance() {
        val mon1 = MonsterAssetResolver.resolve(0)!!
        assertEquals(0, mon1.unitIndex)
        assertEquals("Mon1", mon1.libraryName)
        assertEquals("Data/Mon1.wil", mon1.relativeWilPath)

        val mon2 = MonsterAssetResolver.resolve(11)!!
        assertEquals(1, mon2.unitIndex)
        assertEquals("Mon2", mon2.libraryName)
        assertEquals(230, mon2.frameOffset)

        // aGetMonImg's Dragon branch is commented out; the default remains WMonImg.
        assertEquals("Mon1", MonsterAssetResolver.resolve(800)!!.libraryName)
        assertEquals("Data/Mon1.wil", MonsterAssetResolver.resolve(800)!!.relativeWilPath)
        assertEquals("Effect", MonsterAssetResolver.resolve(903)!!.libraryName)
        assertEquals(200, MonsterAssetResolver.resolve(903)!!.frameOffset)
    }

    @Test
    fun preservesOriginalGetOffsetAppearanceRanges() {
        assertEquals(600, MonsterAssetResolver.getOffset(41))
        assertEquals(440, MonsterAssetResolver.getOffset(132))
        assertEquals(920, MonsterAssetResolver.getOffset(172))
        assertEquals(370, MonsterAssetResolver.getOffset(261))
        assertEquals(0, MonsterAssetResolver.getOffset(1000))
        assertEquals(0, MonsterAssetResolver.getOffset(-1))
    }

    @Test
    fun preservesOriginalDefaultLibraryWhenCustomLoaderIsCommentedOut() {
        val customAppearance = MonsterAssetResolver.resolve(1000)!!
        assertEquals(100, customAppearance.unitIndex)
        assertEquals("Mon1", customAppearance.libraryName)
        assertEquals("Data/Mon1.wil", customAppearance.relativeWilPath)
        assertEquals(0, customAppearance.frameOffset)

        val outOfRange = MonsterAssetResolver.resolve(100000)!!
        assertEquals(10000, outOfRange.unitIndex)
        assertEquals("Data/Mon1.wil", outOfRange.relativeWilPath)
        assertNull(MonsterAssetResolver.resolve(-1))
    }
}
