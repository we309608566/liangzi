package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MagicEffectResolverTest {
    @Test
    fun resolvesOriginalNormalEffectLibraryBranchesAndActiveOffsets() {
        val source = ActionSource.ORIGINAL_CLIENT_SOURCE
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 0, source), MagicEffectResolver.resolve(0, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 600, source), MagicEffectResolver.resolve(3, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 20, source), MagicEffectResolver.resolve(8, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 0, source), MagicEffectResolver.resolve(33, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 0, source), MagicEffectResolver.resolve(48, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 3880, source), MagicEffectResolver.resolve(28, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 3840, source), MagicEffectResolver.resolve(30, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 0, source), MagicEffectResolver.resolve(31, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 0, source), MagicEffectResolver.resolve(80, 0))
    }

    @Test
    fun resolvesOriginalHitLibraryThresholdAndFiveActiveOffsets() {
        val source = ActionSource.ORIGINAL_CLIENT_SOURCE
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 800, source), MagicEffectResolver.resolve(0, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 1410, source), MagicEffectResolver.resolve(1, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 1700, source), MagicEffectResolver.resolve(2, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 3480, source), MagicEffectResolver.resolve(3, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 3390, source), MagicEffectResolver.resolve(4, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 0, source), MagicEffectResolver.resolve(5, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 0, source), MagicEffectResolver.resolve(18, 1))
    }

    @Test
    fun doesNotEnableCommentedOutOrUnsupportedOriginalBranches() {
        assertEquals(
            MagicEffectBase(MagicLibrary.MAGIC, 0, ActionSource.ORIGINAL_CLIENT_SOURCE),
            MagicEffectResolver.resolve(-1, 0)
        )
        assertNull(MagicEffectResolver.resolve(0, 2))
        assertNull(MagicEffectResolver.resolve(0, 3))
    }
    @Test
    fun preservesExactOriginalFixedEffectComponentNamesWithoutGuessingFiles() {
        assertEquals("@WMon14Img", MagicLibraryAssetResolver.dataLibraryName(MagicLibrary.MONSTER14))
        assertEquals("@WMon12Img", MagicLibraryAssetResolver.dataLibraryName(MagicLibrary.MONSTER12))
        assertEquals("Magic2", MagicLibraryAssetResolver.dataLibraryName(MagicLibrary.MAGIC2))
    }

}
