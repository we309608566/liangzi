package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class HumSpellEffectResolverTest {
    @Test fun mapsStandardAndMagic2EffectIndices() {
        assertEquals("WMagicImages", HumSpellEffectResolver.resolve(1, 0)?.libraryKey)
        assertEquals(200 + 3, HumSpellEffectResolver.resolve(2, 3)?.frameIndex)
        assertEquals("WMagic2Images", HumSpellEffectResolver.resolve(9, 0)?.libraryKey)
        assertEquals(20 + 2, HumSpellEffectResolver.resolve(9, 2)?.frameIndex)
        assertEquals("WMagic2Images", HumSpellEffectResolver.resolve(49, 0)?.libraryKey)
        assertEquals(1110, HumSpellEffectResolver.resolve(49, 0)?.frameIndex)
    }

    @Test fun selectsMonAndDragonLibrariesFromGetEffectBaseBranches() {
        assertEquals("WMon21Img", HumSpellEffectResolver.resolve(32, 0)?.libraryKey)
        assertEquals("WMon22Img", HumSpellEffectResolver.resolve(37, 0)?.libraryKey)
        assertEquals("WDragonImg", HumSpellEffectResolver.resolve(83, 0)?.libraryKey)
        assertEquals(180, HumSpellEffectResolver.resolve(83, 0)?.frameIndex)
        assertEquals(350, HumSpellEffectResolver.resolve(90, 0)?.frameIndex)
    }

    @Test fun dragonCoordinateBranchesRequireAndUseWorldTiles() {
        assertNull(HumSpellEffectResolver.resolve(81, 0))
        assertEquals(130, HumSpellEffectResolver.resolve(81, 0, worldX = 84)?.frameIndex)
        assertEquals(140, HumSpellEffectResolver.resolve(81, 0, worldX = 83)?.frameIndex)
        assertNull(HumSpellEffectResolver.resolve(82, 0, worldX = 80))
        assertEquals(150, HumSpellEffectResolver.resolve(82, 0, worldX = 78, worldY = 48)?.frameIndex)
        assertEquals(160, HumSpellEffectResolver.resolve(82, 0, worldX = 77, worldY = 60)?.frameIndex)
    }

    @Test fun preservesDelphiSpellFrameCountOverrides() {
        assertEquals(10, HumSpellEffectResolver.spellFrameCount(22))
        assertEquals(20, HumSpellEffectResolver.spellFrameCount(26))
        assertEquals(15, HumSpellEffectResolver.spellFrameCount(35))
        assertEquals(20, HumSpellEffectResolver.spellFrameCount(43))
        assertEquals(10, HumSpellEffectResolver.spellFrameCount(44))
        assertNotNull(HumSpellEffectResolver.resolve(26, 19))
        assertNull(HumSpellEffectResolver.resolve(26, 20))
        assertNotNull(HumSpellEffectResolver.resolve(35, 14))
        assertNull(HumSpellEffectResolver.resolve(35, 15))
    }

    @Test fun rejectsInvalidEffectNumbersAndFrameOffsets() {
        assertNull(HumSpellEffectResolver.resolve(0, 0))
        assertNull(HumSpellEffectResolver.resolve(91, 0))
        assertNull(HumSpellEffectResolver.resolve(1, -1))
        assertNull(HumSpellEffectResolver.resolve(1, 10))
    }
}
