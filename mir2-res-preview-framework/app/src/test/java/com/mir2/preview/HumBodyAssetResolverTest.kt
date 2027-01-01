package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HumBodyAssetResolverTest {
    @Test
    fun resolvesSharedHumLibraryWithFeatureIndexedFrames() {
        val male = HumBodyAssetResolver.resolve(2, 0, 17)!!
        assertEquals(0, male.librarySlot)
        assertEquals("Hum", male.libraryName)
        assertEquals("Data/Hum.wil", male.relativeWilPath)
        assertEquals(1217, male.imageIndex)

        val female = HumBodyAssetResolver.resolve(2, 1, 17)!!
        assertEquals(0, female.librarySlot)
        assertEquals("Data/Hum.wil", female.relativeWilPath)
        assertEquals(1217, female.imageIndex)
    }

    @Test
    fun resolvesDynamicGraphicsHumanByFileIndexAndSex() {
        val male = HumBodyAssetResolver.resolve(100, 0, 17)!!
        assertEquals(50, male.librarySlot)
        assertEquals("50", male.libraryName)
        assertEquals("Graphics/Human/50.wil", male.relativeWilPath)
        assertEquals(17, male.imageIndex)

        val female = HumBodyAssetResolver.resolve(101, 1, 17)!!
        assertEquals(50, female.librarySlot)
        assertEquals("Graphics/Human/50.wil", female.relativeWilPath)
        assertEquals(617, female.imageIndex)

        val high = HumBodyAssetResolver.resolve(255, 1, 5)!!
        assertEquals(127, high.librarySlot)
        assertEquals("Graphics/Human/127.wil", high.relativeWilPath)
        assertEquals(605, high.imageIndex)
    }

    @Test
    fun rejectsInvalidDressSexAndFrame() {
        assertNull(HumBodyAssetResolver.resolve(-1, 0, 0))
        assertNull(HumBodyAssetResolver.resolve(256, 0, 0))
        assertNull(HumBodyAssetResolver.resolve(4, 2, 0))
        assertNull(HumBodyAssetResolver.resolve(4, 0, 600))
    }
}
