package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonsterAssetResolverTest {
    @Test
    fun usesOnlyOriginalDfmVerifiedMonsterComponentFileBindings() {
        val mon1 = MonsterAssetResolver.resolve(0)!!
        assertEquals(1, mon1.unitIndex)
        assertEquals("WMonImg", mon1.componentName)
        assertEquals("Mon1", mon1.libraryName)
        assertEquals("Data/Mon1.wil", mon1.relativeWilPath)

        val mon4 = MonsterAssetResolver.resolve(30)!!
        assertEquals("WMon4Img", mon4.componentName)
        assertEquals("Mon4", mon4.libraryName)

        val mon7 = MonsterAssetResolver.resolve(60)!!
        assertEquals("Mon7", mon7.libraryName)

        val mon10 = MonsterAssetResolver.resolve(90)!!
        assertEquals("Mon10", mon10.libraryName)
    }

    @Test
    fun leavesUnverifiedOriginalComponentsDisabledAndKeepsOriginalDefault() {
        val mon2 = MonsterAssetResolver.resolve(10)!!
        assertEquals("WMon2Img", mon2.componentName)
        assertNull(mon2.libraryName)

        val mon13 = MonsterAssetResolver.resolve(120)!!
        assertEquals("WMon13Img", mon13.componentName)
        assertNull(mon13.libraryName)

        val effect = MonsterAssetResolver.resolve(900)!!
        assertEquals("WEffectImg", effect.componentName)
        assertNull(effect.libraryName)

        // Unhandled Appr values, including >=1000, keep aGetMonImg's WMonImg default.
        val fallback = MonsterAssetResolver.resolve(1000)!!
        assertEquals("WMonImg", fallback.componentName)
        assertEquals("Mon1", fallback.libraryName)
        assertNull(MonsterAssetResolver.resolve(-1))
    }

    @Test
    fun preservesOriginalGetOffsetValuesAndHighAppearanceEarlyExit() {
        assertEquals(600, MonsterAssetResolver.getOffset(41))
        assertEquals(440, MonsterAssetResolver.getOffset(132))
        assertEquals(920, MonsterAssetResolver.getOffset(172))
        assertEquals(3810, MonsterAssetResolver.getOffset(259))
        assertEquals(0, MonsterAssetResolver.getOffset(1000))
        assertEquals(0, MonsterAssetResolver.getOffset(-1))
    }
}
