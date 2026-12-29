package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WilAssetPairingTest {
    @Test fun pairsWixCaseInsensitively() {
        val result = WilAssetPairing.pair(listOf("Hum.WIL", "hum.wix", "Magic.wil", "other.txt"))
        assertEquals(2, result.size)
        assertEquals("Hum.WIL", result[0].wilName)
        assertTrue(result[0].hasWixIndex)
        assertEquals("Magic.wil", result[1].wilName)
        assertFalse(result[1].hasWixIndex)
    }

    @Test fun ignoresBlankNamesAndSortsDeterministically() {
        val result = WilAssetPairing.pair(listOf("", "z.wil", "A.WIL", "a.WIX", "  "))
        assertEquals(listOf("A.WIL", "z.wil"), result.map { it.wilName })
        assertTrue(result[0].hasWixIndex)
        assertFalse(result[1].hasWixIndex)
    }

    @Test fun excludesAmbiguousCaseVariantsInsteadOfPairingArbitrarily() {
        val result = WilAssetPairing.pair(
            listOf("Hum.wil", "HUM.WIL", "hum.wix", "Magic.wil", "magic.WIX", "MAGIC.wix")
        )
        assertEquals(listOf("Magic.wil"), result.map { it.wilName })
        assertFalse(result.single().hasWixIndex)
    }

    @Test fun excludesRepeatedIdenticalDisplayNames() {
        val result = WilAssetPairing.pair(listOf("Hum.wil", "Hum.wil", "Hum.wix"))
        assertTrue(result.isEmpty())
    }

    @Test fun rejectsPathLikeAndControlCharacterNamesDuringDiscovery() {
        val result = WilAssetPairing.pair(
            listOf("Hum.wil", "../Escape.wil", "folder/Other.wil", "Bad\u0000.wil", "Line\n.wil")
        )
        assertEquals(listOf("Hum.wil"), result.map { it.wilName })
    }
}
