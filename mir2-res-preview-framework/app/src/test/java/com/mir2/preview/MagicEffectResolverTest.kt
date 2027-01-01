package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MagicEffectResolverTest {
    @Test
    fun resolvesPrimaryNormalEffectLibraryBranchesAndOffsets() {
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(0, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC99, 568, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(3, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 20, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(8, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC7, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(8, 0, MagicEffectContext(magic7Initialized = true)))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC6, 80, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(33, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MONSTER21, 3840, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(31, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 870, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(54, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC10, 360, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(57, 0))
        assertEquals(MagicEffectBase(MagicLibrary.DRAGON, 130, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(80, 0, MagicEffectContext(playerX = 84)))
        assertEquals(MagicEffectBase(MagicLibrary.DRAGON, 160, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(81, 0, MagicEffectContext(playerX = 77, playerY = 50)))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC99, 588, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(100, 0))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 1370, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(123, 0))
    }

    @Test
    fun resolvesPrimaryHitAndCboEffectBranches() {
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC, 1410, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(1, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC2, 40, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(2, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC6, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(3, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC4, 310, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(5, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC5, 470, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(16, 1))
        assertEquals(MagicEffectBase(MagicLibrary.MAIN99, 1530, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(18, 1))
        assertEquals(MagicEffectBase(MagicLibrary.CBO_EFFECT, 160, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(0, 2))
        assertEquals(MagicEffectBase(MagicLibrary.MAGIC6, 510, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
            MagicEffectResolver.resolve(8, 2))
    }

    @Test
    fun refusesCoordinateDependentBranchesWithoutRequiredContext() {
        assertNull(MagicEffectResolver.resolve(80, 0))
        assertNull(MagicEffectResolver.resolve(81, 0, MagicEffectContext(playerX = 80)))
        assertNull(MagicEffectResolver.resolve(-1, 0))
        assertNull(MagicEffectResolver.resolve(0, 3))
    }
}
