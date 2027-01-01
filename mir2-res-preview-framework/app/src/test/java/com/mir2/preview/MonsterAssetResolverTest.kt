package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonsterAssetResolverTest {
    @Test
    fun resolvesExactGetMonImgComponentBranches() {
        val mon1 = MonsterAssetResolver.resolve(0)!!
        assertEquals(1, mon1.unitIndex)
        assertEquals("Mon1", mon1.libraryName)
        assertEquals("Data/Mon1.wil", mon1.relativeWilPath)
        assertEquals(ActionSource.SECONDARY_REFERENCE_SOURCE, mon1.source)

        val mon2 = MonsterAssetResolver.resolve(11)!!
        assertEquals(2, mon2.unitIndex)
        assertEquals("Mon2", mon2.libraryName)
        assertEquals(230, mon2.frameOffset)

        val dragon = MonsterAssetResolver.resolve(800)!!
        assertEquals("@g_WDragonImages", dragon.libraryName)
        assertEquals("g_WDragonImages (filename unresolved)", dragon.relativeWilPath)

        val npc0 = MonsterAssetResolver.resolve(803)!!
        assertEquals("@g_WNpcs[0]", npc0.libraryName)
        val npc1 = MonsterAssetResolver.resolve(808)!!
        assertEquals("@g_WNpcs[1]", npc1.libraryName)

        val kuLou = MonsterAssetResolver.resolve(810)!!
        assertEquals("@g_WKuLouImages", kuLou.libraryName)

        val effect = MonsterAssetResolver.resolve(900)!!
        assertEquals("Effect", effect.libraryName)
        assertEquals(80, effect.frameOffset)

        val mon34 = MonsterAssetResolver.resolve(904)!!
        assertEquals("@g_WMons[34]", mon34.libraryName)

        val ride = MonsterAssetResolver.resolve(1100)!!
        assertEquals("@g_WRideImages", ride.libraryName)
    }

    @Test
    fun preservesExactPrimaryGetOffsetValues() {
        assertEquals(600, MonsterAssetResolver.getOffset(41))
        assertEquals(440, MonsterAssetResolver.getOffset(132))
        assertEquals(1280, MonsterAssetResolver.getOffset(172))
        assertEquals(340, MonsterAssetResolver.getOffset(261))
        assertEquals(2610, MonsterAssetResolver.getOffset(234))
        assertEquals(2700, MonsterAssetResolver.getOffset(219))
        assertEquals(3060, MonsterAssetResolver.getOffset(1000))
        assertEquals(4800, MonsterAssetResolver.getOffset(1108))
        assertEquals(0, MonsterAssetResolver.getOffset(-1))
    }

    @Test
    fun verifiesPrimaryGetOffsetSpecialRaceTables() {
        val cases = mapOf(
            184 to 1574, 189 to 0,
            196 to 2390, 207 to 3060,
            219 to 2700, 231 to 680,
            244 to 1400, 259 to 4170,
            268 to 0, 275 to 1910,
            281 to 600, 292 to 720,
            329 to 4440, 330 to 4,
            507 to 3970, 519 to 5640,
            529 to 4060, 537 to 3780,
            549 to 5870, 559 to 5900,
            569 to 4720, 808 to 966,
            819 to 3240, 906 to 1790,
            1004 to 4030, 1109 to 5400,
            1509 to 5400
        )
        cases.forEach { (appearance, expected) ->
            assertEquals("Appr=$appearance", expected, MonsterAssetResolver.getOffset(appearance))
        }
    }

    @Test
    fun unresolvedSourceComponentsAreNotGuessedAsDataOrDynamicFiles() {
        val ride = MonsterAssetResolver.resolve(1100)!!
        assertEquals("@g_WRideImages", ride.libraryName)
        assertEquals("g_WRideImages (filename unresolved)", ride.relativeWilPath)

        val unresolvedMon = MonsterAssetResolver.resolve(1000)!!
        assertEquals("@g_WMons[101]", unresolvedMon.libraryName)
        assertEquals("g_WMons[101] (filename unresolved; MONSCOUNT/file binding not verified)", unresolvedMon.relativeWilPath)
        assertNull(MonsterAssetResolver.resolve(-1))
    }
}
