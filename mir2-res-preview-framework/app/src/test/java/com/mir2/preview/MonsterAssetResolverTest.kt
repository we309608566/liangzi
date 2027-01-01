package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Test

class MonsterAssetResolverTest {
    @Test
    fun resolvesOriginalGetMonImgDataLibraryPatterns() {
        val mon1 = MonsterAssetResolver.resolve(0)
        assertEquals(0, mon1.unitIndex)
        assertEquals("Mon1", mon1.libraryName)
        assertEquals("Data/Mon1.wil", mon1.relativeWilPath)

        val mon4 = MonsterAssetResolver.resolve(30)
        assertEquals(3, mon4.unitIndex)
        assertEquals("Mon4", mon4.libraryName)
        assertEquals("Data/Mon4.wil", mon4.relativeWilPath)

        assertEquals("Mon7", MonsterAssetResolver.resolve(60).libraryName)
        assertEquals("Mon10", MonsterAssetResolver.resolve(90).libraryName)
        assertEquals("Mon19", MonsterAssetResolver.resolve(180).libraryName)
    }

    @Test
    fun resolvesAllEighteenDfmBoundMonsterComponentsWithoutOffByOneErrors() {
        for (unit in 0..17) {
            val asset = MonsterAssetResolver.resolve(unit * 10)
            assertEquals(unit, asset.unitIndex)
            assertEquals("Mon${unit + 1}", asset.libraryName)
            assertEquals("Data/Mon${unit + 1}.wil", asset.relativeWilPath)
        }
    }

    @Test
    fun resolvesOriginalSpecialAndDynamicLibraryBranches() {
        assertEquals("Dragon", MonsterAssetResolver.resolve(800).libraryName)
        assertEquals("Data/Dragon.wil", MonsterAssetResolver.resolve(800).relativeWilPath)
        assertEquals("Effect", MonsterAssetResolver.resolve(900).libraryName)
        assertEquals("Data/Effect.wil", MonsterAssetResolver.resolve(900).relativeWilPath)

        val dynamic = MonsterAssetResolver.resolve(1000)
        assertEquals(1000, dynamic.unitIndex)
        assertEquals("1000", dynamic.libraryName)
        assertEquals("Graphics/Monster/1000.wil", dynamic.relativeWilPath)

        val maxArrayUnit = MonsterAssetResolver.resolve(99999)
        assertEquals(9999, maxArrayUnit.unitIndex)
        assertEquals("9999", maxArrayUnit.libraryName)
        assertEquals("Graphics/Monster/9999.wil", maxArrayUnit.relativeWilPath)

        val overflow = MonsterAssetResolver.resolve(100000)
        assertEquals(0, overflow.unitIndex)
        assertEquals("Mon1", overflow.libraryName)
        assertEquals("Data/Mon1.wil", overflow.relativeWilPath)

        // Delphi div truncates toward zero; Appr=-1 resolves unit zero.
        val negative = MonsterAssetResolver.resolve(-1)
        assertEquals(0, negative.unitIndex)
        assertEquals("Mon1", negative.libraryName)
    }

    @Test
    fun preservesOriginalGetOffsetValuesAndHighAppearanceEarlyExit() {
        assertEquals(600, MonsterAssetResolver.getOffset(41))
        assertEquals(440, MonsterAssetResolver.getOffset(132))
        assertEquals(920, MonsterAssetResolver.getOffset(172))
        assertEquals(3810, MonsterAssetResolver.getOffset(259))
        assertEquals(0, MonsterAssetResolver.getOffset(1000))
        assertEquals(-280, MonsterAssetResolver.getOffset(-1))
    }
}
