package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MagicLibraryAssetResolverTest {
    @Test
    fun resolvesOnlyObservedDataLibraryStemsAndKeepsOtherSourceComponentsSymbolic() {
        // ClMain.dfm explicitly binds these effect components to Data/Mon14.wil and Data/Mon12.wil.
        assertEquals("Magic", MagicLibraryAssetResolver.dataLibraryName(MagicLibrary.MAGIC))
        assertEquals("Magic2", MagicLibraryAssetResolver.dataLibraryName(MagicLibrary.MAGIC2))
        assertEquals("Mon14", MagicLibraryAssetResolver.dataLibraryName(MagicLibrary.MONSTER14))
        assertEquals("Mon12", MagicLibraryAssetResolver.dataLibraryName(MagicLibrary.MONSTER12))
        assertEquals("@g_WMagic7Images", MagicLibraryAssetResolver.dataLibraryName(MagicLibrary.MAGIC7))
        assertEquals("@g_WMons[21]", MagicLibraryAssetResolver.dataLibraryName(MagicLibrary.MONSTER21))
    }

    @Test
    fun fixedEffectFrameRangesFitTheHighPriorityWixIndexCounts() {
        // Data/Mon14.WIX = 3,168 bytes => 780 offset entries.
        val groundSpike = FixedMagicEffectResolver.resolveClMainType(1)!!
        assertEquals(MagicLibrary.MONSTER14, groundSpike.library)
        assertTrue(groundSpike.frameStart + groundSpike.frameCount <= 780)

        // Data/Mon12.WIX = 14,488 bytes => 3,610 offset entries.
        val death = FixedMagicEffectResolver.resolveMonsterDeath(120L)!!
        assertEquals(MagicLibrary.MONSTER12, death.library)
        assertTrue(death.frameStart + death.frameCount <= 3610)
    }
}
