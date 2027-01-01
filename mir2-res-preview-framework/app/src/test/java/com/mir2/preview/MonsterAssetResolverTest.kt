package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonsterAssetResolverTest {
    @Test
    fun resolvesActiveGetMonImgLibraryBranches() {
        val mon1 = MonsterAssetResolver.resolve(0)!!
        assertEquals(0, mon1.unitIndex)
        assertEquals("Mon1", mon1.libraryName)
        assertEquals("Data/Mon1.wil", mon1.relativeWilPath)

        val mon2 = MonsterAssetResolver.resolve(11)!!
        assertEquals(1, mon2.unitIndex)
        assertEquals("Mon2", mon2.libraryName)
        assertEquals(230, mon2.frameOffset)

        val mon19 = MonsterAssetResolver.resolve(180)!!
        assertEquals("Mon19", mon19.libraryName)
        assertEquals("Data/Mon19.wil", mon19.relativeWilPath)

        val dragon = MonsterAssetResolver.resolve(803)!!
        assertEquals("Dragon", dragon.libraryName)
        assertEquals("Data/Dragon.wil", dragon.relativeWilPath)
        assertEquals(301, dragon.frameOffset)

        val effect = MonsterAssetResolver.resolve(903)!!
        assertEquals("Effect", effect.libraryName)
        assertEquals(200, effect.frameOffset)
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
    fun resolvesCustomMonsterFilesAndOriginalArrayBounds() {
        val custom = MonsterAssetResolver.resolve(1000)!!
        assertEquals(1000, custom.unitIndex)
        assertNull(custom.libraryName)
        assertEquals("Graphics/Monster/1000.wil", custom.relativeWilPath)
        assertEquals(0, custom.frameOffset)

        val outOfRange = MonsterAssetResolver.resolve(100000)!!
        assertEquals(0, outOfRange.unitIndex)
        assertEquals("Mon1", outOfRange.libraryName)
        assertEquals("Data/Mon1.wil", outOfRange.relativeWilPath)
        assertNull(MonsterAssetResolver.resolve(-1))
    }
}
