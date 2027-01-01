package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeaponAssetResolverTest {
    @Test
    fun resolvesBaseWeaponLibraryIndexFromWeaponFeature() {
        val request = WeaponAssetResolver.resolve(4, 0, 17)!!
        assertEquals(2, request.fileIndex)
        assertTrue(request.usesBaseWeaponLibrary)
        assertEquals("Data/Weapon.wil", request.relativeWilPath)
        assertEquals(600 * 4 + 17, request.imageIndex)
    }

    @Test
    fun resolvesSourceVerifiedDynamicWeaponDirectoryAndSexRelativeFrame() {
        val request = WeaponAssetResolver.resolve(202, 0, 17)!!
        assertEquals(101, request.fileIndex)
        assertFalse(request.usesBaseWeaponLibrary)
        assertEquals("Graphics/Weapon/101.wil", request.relativeWilPath)
        assertEquals(17, request.imageIndex)

        val female = WeaponAssetResolver.resolve(203, 1, 23)!!
        assertEquals(101, female.fileIndex)
        assertEquals(600 + 23, female.imageIndex)
    }

    @Test
    fun rejectsInvalidWeaponFeatureSexAndFrame() {
        assertNull(WeaponAssetResolver.resolve(-1, 0, 0))
        assertNull(WeaponAssetResolver.resolve(4, 2, 0))
        assertNull(WeaponAssetResolver.resolve(4, 0, 600))
    }
}
