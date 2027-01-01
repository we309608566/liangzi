package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeaponAssetResolverTest {
    @Test
    fun resolvesPrimaryWeaponLibrarySlotsAndFrameRanges() {
        val first = WeaponAssetResolver.resolve(4, 17)!!
        assertEquals(0, first.librarySlot)
        assertEquals("Weapon", first.libraryName)
        assertEquals("Data/Weapon.wil", first.relativeWilPath)
        assertEquals(600 * 4 + 17, first.imageIndex)

        val second = WeaponAssetResolver.resolve(76, 17)!!
        assertEquals(1, second.librarySlot)
        assertEquals("Weapon2", second.libraryName)
        assertEquals("Data/Weapon2.wil", second.relativeWilPath)
        assertEquals(17, second.imageIndex)

        val third = WeaponAssetResolver.resolve(118, 17)!!
        assertEquals(2, third.librarySlot)
        assertEquals("Weapon3", third.libraryName)
        assertEquals("Data/Weapon3.wil", third.relativeWilPath)
        assertEquals(17, third.imageIndex)

        val fourth = WeaponAssetResolver.resolve(200, 17)!!
        assertEquals(3, fourth.librarySlot)
        assertEquals("@g_WWeapons[3]", fourth.libraryName)
        assertEquals(17, fourth.imageIndex)
    }

    @Test
    fun preservesSourceRangesEvenWhenCurrentDataPairIsShorter() {
        assertEquals(600 * (103 - 76) + 5, WeaponAssetResolver.resolve(103, 5)!!.imageIndex)
        assertEquals(600 * (117 - 76) + 5, WeaponAssetResolver.resolve(117, 5)!!.imageIndex)
        assertEquals(600 * (127 - 118) + 5, WeaponAssetResolver.resolve(127, 5)!!.imageIndex)
        assertEquals(600 * (199 - 118) + 5, WeaponAssetResolver.resolve(199, 5)!!.imageIndex)
    }

    @Test
    fun rejectsInvalidWeaponFeatureAndFrame() {
        assertNull(WeaponAssetResolver.resolve(-1, 0))
        assertNull(WeaponAssetResolver.resolve(256, 0))
        assertNull(WeaponAssetResolver.resolve(4, 600))
    }
}
