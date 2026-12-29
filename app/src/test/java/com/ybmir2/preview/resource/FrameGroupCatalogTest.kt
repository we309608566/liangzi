package com.ybmir2.preview.resource

import org.junit.Assert.*
import org.junit.Test

class FrameGroupCatalogTest {
    @Test fun loadsFiveColumnCsvAndNormalizesWilNames() {
        val result = FrameGroupCatalog.load(
            "groupName,wilName,startFrame,frameCount,intervalMs\nidle,Hum.WIL,0,8,100\n",
            mapOf("hum.wil" to 20)
        )
        assertTrue(result.usedExternalCsv)
        assertNull(result.warning)
        assertEquals(1, result.groups.size)
        assertEquals("hum.wil", result.groups.single().wilKey)
        assertEquals(8, result.groups.single().totalFrame)
    }

    @Test fun readsLayerOrdinalAndOptionalOneShotMode() {
        val result = FrameGroupCatalog.load(
            "groupName,wilName,startFrame,frameCount,intervalMs,layerOrdinal,playMode\\ncast,Hum.wil,4,3,80,2,once\\n",
            mapOf("Hum.wil" to 10)
        )
        assertTrue(result.usedExternalCsv)
        assertEquals(2, result.groups.single().layer)
        assertEquals(FramePlayMode.ONCE, result.groups.single().playMode)
    }

    @Test fun acceptsSixColumnsAndDefaultsPlaybackToLoop() {
        val result = FrameGroupCatalog.load("idle,Hum.wil,0,2,90,3", mapOf("Hum.wil" to 2))
        assertTrue(result.usedExternalCsv)
        assertEquals(3, result.groups.single().layer)
        assertEquals(FramePlayMode.LOOP, result.groups.single().playMode)
    }

    @Test fun invalidLayerOrPlayModeRejectsWholeCsv() {
        val badLayer = FrameGroupCatalog.load("idle,Hum.wil,0,2,90,-1", mapOf("Hum.wil" to 2))
        assertFalse(badLayer.usedExternalCsv)
        val badMode = FrameGroupCatalog.load("idle,Hum.wil,0,2,90,0,random", mapOf("Hum.wil" to 2))
        assertFalse(badMode.usedExternalCsv)
    }
    @Test fun acceptsUtf8BomAndHeaderAfterComment() {
        val result = FrameGroupCatalog.load(
            "\uFEFF# local notes\ngroupName,wilName,startFrame,frameCount,intervalMs\nidle,Hum.wil,0,2,90",
            mapOf("Hum.wil" to 2)
        )
        assertTrue(result.usedExternalCsv)
        assertEquals("idle", result.groups.single().name)
    }

    @Test fun supportsQuotedCommasAndEscapedQuotesInGroupNames() {
        val result = FrameGroupCatalog.load(
            "${'"'}idle, ${'"'}${'"'}ready${'"'}${'"'}${'"'},Hum.wil,0,2,90",
            mapOf("Hum.wil" to 2)
        )
        assertTrue(result.usedExternalCsv)
        assertEquals("idle, \"ready\"", result.groups.single().name)
    }

    @Test fun malformedQuotedFieldRejectsWholeCsv() {
        val result = FrameGroupCatalog.load(
            "\"idle,Hum.wil,0,2,90",
            mapOf("Hum.wil" to 2)
        )
        assertFalse(result.usedExternalCsv)
        assertTrue(result.warning!!.contains("unterminated quoted field"))
    }

    @Test fun generatesContiguousGroupsWhenCsvIsMissing() {
        val result = FrameGroupCatalog.load(null, mapOf("Hum.wil" to 25), generatedGroupSize = 12)
        assertFalse(result.usedExternalCsv)
        assertEquals(listOf(12, 12, 1), result.groups.map { it.totalFrame })
        assertEquals(listOf(0, 12, 24), result.groups.map { it.startFrame })
    }

    @Test fun invalidCsvFallsBackInsteadOfPartiallyApplyingRows() {
        val result = FrameGroupCatalog.load(
            "idle,Hum.wil,0,8,100\nattack,Missing.wil,8,4,100",
            mapOf("Hum.wil" to 20)
        )
        assertFalse(result.usedExternalCsv)
        assertTrue(result.warning!!.contains("WIL not found"))
        assertTrue(result.groups.isNotEmpty())
        assertTrue(result.groups.none { it.name == "idle" })
    }

    @Test fun rejectsOutOfRangeAndZeroLengthGroups() {
        val outOfRange = FrameGroupCatalog.load("idle,Hum.wil,18,4,100", mapOf("Hum.wil" to 20))
        assertFalse(outOfRange.usedExternalCsv)
        assertTrue(outOfRange.warning!!.contains("exceeds"))
        val empty = FrameGroupCatalog.load("idle,Hum.wil,0,0,100", mapOf("Hum.wil" to 20))
        assertFalse(empty.usedExternalCsv)
    }

    @Test fun supportsCommentsAndEmptyFilesFallback() {
        val result = FrameGroupCatalog.load(
            "# local group notes\n\nidle,Hum.wil,0,2,90",
            mapOf("Hum.wil" to 2)
        )
        assertTrue(result.usedExternalCsv)
        assertEquals(1, result.groups.size)
        assertFalse(FrameGroupCatalog.load("", mapOf("Hum.wil" to 2)).usedExternalCsv)
    }
}
