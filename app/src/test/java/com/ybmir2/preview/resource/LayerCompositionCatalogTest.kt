package com.ybmir2.preview.resource

import org.junit.Assert.*
import org.junit.Test

class LayerCompositionCatalogTest {
    private val groups = listOf(
        FrameGroupDef(0, "body", "Hum.wil", 0, 4, 100, 0),
        FrameGroupDef(1, "weapon", "Hum.wil", 10, 4, 100, 1),
        FrameGroupDef(2, "effect", "Magic.wil", 20, 4, 100, 2),
        FrameGroupDef(3, "idle", "Hum.wil", 30, 6, 120, 0)
    )

    @Test fun loadsOnlyExplicitCompositionAndSortsByLayer() {
        val result = LayerCompositionCatalog.load(
            "compositionName,wilName,groupName\nhero,Hum.wil,weapon\nhero,Hum.wil,body",
            groups
        )
        assertTrue(result.usedExternalCsv)
        assertEquals("hero", result.compositions.single().name)
        assertEquals(listOf("body", "weapon"), result.compositions.single().members.map { it.name })
    }

    @Test fun acceptsDifferentWilFilesWhenExplicitlyReferenced() {
        val result = LayerCompositionCatalog.load(
            "spell,Hum.wil,body\nspell,Magic.wil,effect",
            groups
        )
        assertTrue(result.usedExternalCsv)
        assertEquals(listOf("body", "effect"), result.compositions.single().members.map { it.name })
    }

    @Test fun rejectsUnknownOrAmbiguousGroupReferences() {
        val unknown = LayerCompositionCatalog.load("x,Hum.wil,missing\nx,Magic.wil,effect", groups)
        assertFalse(unknown.usedExternalCsv)
        val duplicateRows = groups + groups[0].copy(index = 4)
        val ambiguous = LayerCompositionCatalog.load("x,Hum.wil,body\nx,Magic.wil,effect", duplicateRows)
        assertFalse(ambiguous.usedExternalCsv)
    }

    @Test fun rejectsSingleMemberAndDuplicateMembers() {
        val single = LayerCompositionCatalog.load("x,Hum.wil,body", groups)
        assertFalse(single.usedExternalCsv)
        val duplicate = LayerCompositionCatalog.load(
            "x,Hum.wil,body\nx,Hum.wil,body", groups
        )
        assertFalse(duplicate.usedExternalCsv)
    }

    @Test fun rejectsUnsynchronizedFrameCountsOrIntervals() {
        val countMismatch = LayerCompositionCatalog.load(
            "x,Hum.wil,body\nx,Hum.wil,idle", groups
        )
        assertFalse(countMismatch.usedExternalCsv)
        val intervalMismatch = LayerCompositionCatalog.load(
            "x,Hum.wil,body\nx,Magic.wil,effect",
            groups.map { if (it.index == 2) it.copy(intervalMs = 80) else it }
        )
        assertFalse(intervalMismatch.usedExternalCsv)
    }

    @Test fun noCsvMeansNoInventedCompositions() {
        val result = LayerCompositionCatalog.load(null, groups)
        assertFalse(result.usedExternalCsv)
        assertTrue(result.compositions.isEmpty())
    }
}
