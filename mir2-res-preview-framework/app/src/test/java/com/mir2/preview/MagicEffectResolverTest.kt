package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MagicEffectResolverTest {
    @Test
    fun resolvesNormalEffectsToOriginalMagicLibrariesAndOffsets() {
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 0, ActionSource.ORIGINAL_DELPHI_BASELINE),
            MagicEffectResolver.resolve(0, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 20, ActionSource.ORIGINAL_DELPHI_BASELINE),
            MagicEffectResolver.resolve(8, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 1790, ActionSource.ORIGINAL_DELPHI_BASELINE),
            MagicEffectResolver.resolve(26, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 0, ActionSource.ORIGINAL_DELPHI_BASELINE),
            MagicEffectResolver.resolve(27, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 0, ActionSource.ORIGINAL_DELPHI_BASELINE),
            MagicEffectResolver.resolve(33, 0))
    }

    @Test
    fun resolvesHitEffectsAndKeepsUnknownTypesUnmapped() {
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 3390, ActionSource.ORIGINAL_DELPHI_BASELINE),
            MagicEffectResolver.resolve(4, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 0, ActionSource.ORIGINAL_DELPHI_BASELINE),
            MagicEffectResolver.resolve(5, 1))
        assertNull(MagicEffectResolver.resolve(0, 2))
        assertNull(MagicEffectResolver.resolve(-1, 0))
    }
}
