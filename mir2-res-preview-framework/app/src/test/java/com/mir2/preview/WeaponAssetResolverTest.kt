package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeaponAssetResolverTest {
    @Test
    fun resolvesOriginalSharedWeaponLibraryWithFeatureIndexedFrames() {
        val male = WeaponAssetResolver.resolve(4, 0, 17)!!
        assertEquals(0, male.librarySlot)
        assertEquals("Weapon", male.libraryName)
        assertEquals("Data/Weapon.wil", male.relativeWilPath)
        assertEquals(600 * 4 + 17, male.imageIndex)

        val female = WeaponAssetResolver.resolve(4, 1, 17)!!
        assertEquals(0, female.librarySlot)
        assertEquals("Weapon", female.libraryName)
        assertEquals(600 * 4 + 17, female.imageIndex)

        // Original source uses the Weapon feature directly for the shared file;
        // sex only changes FileIdx for the dynamic-file branch.
        assertEquals(17, WeaponAssetResolver.resolve(0, 1, 17)!!.imageIndex)
        assertEquals(617, WeaponAssetResolver.resolve(1, 0, 17)!!.imageIndex)
    }

    @Test
    fun resolvesDynamicGraphicsWeaponFilesBySexSpecificFrameRange() {
        val male = WeaponAssetResolver.resolve(200, 0, 17)!!
        assertEquals(100, male.librarySlot)
        assertEquals("100", male.libraryName)
        assertEquals("Graphics/Weapon/100.wil", male.relativeWilPath)
        assertEquals(17, male.imageIndex)

        val female = WeaponAssetResolver.resolve(201, 1, 17)!!
        assertEquals(100, female.librarySlot)
        assertEquals("Graphics/Weapon/100.wil", female.relativeWilPath)
        assertEquals(617, female.imageIndex)

        val high = WeaponAssetResolver.resolve(255, 1, 5)!!
        assertEquals(127, high.librarySlot)
        assertEquals("Graphics/Weapon/127.wil", high.relativeWilPath)
        assertEquals(605, high.imageIndex)
    }

    @Test
    fun rejectsInvalidWeaponFeatureSexAndFrame() {
        assertNull(WeaponAssetResolver.resolve(-1, 0, 0))
        assertNull(WeaponAssetResolver.resolve(256, 0, 0))
        assertNull(WeaponAssetResolver.resolve(4, 2, 0))
        assertNull(WeaponAssetResolver.resolve(4, 0, 600))
    }
}
