package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class DelphiMagicDispatchTableTest {
    @Test
    fun resolvesSpecialMagicBranchesWithoutInventingMissingTiming() {
        val fireGun = DelphiMagicDispatchTable.resolve(5, 1)!!
        assertEquals(DelphiMagicRuntimeKind.FIRE_GUN, fireGun.runtimeKind)
        assertEquals(930, fireGun.initialFrameBase)
        assertEquals(50, fireGun.frameTimeMs)
        assertEquals(6, fireGun.trailNodeCount)
        assertEquals(800, fireGun.emissionDurationMs)
        assertEquals(DelphiMagicTargetMode.FIXED_MAP_POINT, fireGun.targetMode)
        assertNull(fireGun.initialFrameCount)
        assertNull(fireGun.explosionFrameCount)

        val thunder = DelphiMagicDispatchTable.resolve(7, 9)!!
        assertEquals("Magic2", thunder.libraryKey)
        assertEquals(10, thunder.initialFrameBase)
        assertEquals(6, thunder.explosionFrameCount)
        assertNull(thunder.initialFrameCount)
        assertEquals(50, thunder.frameTimeMs)

        val alternateThunder = DelphiMagicDispatchTable.resolve(14, 0)!!
        assertEquals(140, alternateThunder.initialFrameBase)
        assertEquals(10, alternateThunder.explosionFrameCount)
        assertEquals(50, alternateThunder.frameTimeMs)

        val lighting = DelphiMagicDispatchTable.resolve(6, 1)!!
        assertEquals(970, lighting.initialFrameBase)
        assertEquals(10, lighting.explosionFrameCount)
        assertEquals(50, lighting.frameTimeMs)
        assertEquals(DelphiMagicTargetMode.TRACK_ACTOR, lighting.targetMode)
    }

    @Test
    fun resolvesBujaukAndMonsterBranchesByEffectNumber() {
        val explo10 = DelphiMagicDispatchTable.resolve(8, 10)!!
        val explo17 = DelphiMagicDispatchTable.resolve(8, 17)!!
        assertEquals(1160, explo10.initialFrameBase)
        assertEquals(1360, explo10.explosionFrameBase)
        assertEquals(1540, explo17.explosionFrameBase)
        assertEquals(3, explo17.initialFrameCount)
        assertEquals(10, explo17.explosionFrameCount)
        assertEquals(50, explo17.frameTimeMs)
        assertEquals(3, explo10.initialFrameCount)
        assertEquals(10, explo10.explosionFrameCount)
        assertEquals(50, explo10.frameTimeMs)
        assertEquals(DelphiMagicTargetMode.TRACK_ACTOR, explo10.targetMode)

        val ground11 = DelphiMagicDispatchTable.resolve(9, 11)!!
        val ground12 = DelphiMagicDispatchTable.resolve(9, 12)!!
        val ground46 = DelphiMagicDispatchTable.resolve(9, 46)!!
        assertEquals(3, ground11.initialFrameCount)
        assertEquals(16, ground11.explosionFrameCount)
        assertEquals(3, ground12.initialFrameCount)
        assertEquals(16, ground12.explosionFrameCount)
        assertEquals(3, ground46.initialFrameCount)
        assertEquals(24, ground46.explosionFrameCount)
        assertEquals(50, ground46.frameTimeMs)
        assertEquals(1320, ground11.explosionFrameBase)
        assertEquals(1340, ground12.explosionFrameBase)
        assertEquals("Magic", ground11.explosionLibraryKey)
        assertEquals(950, ground46.explosionFrameBase)
        assertEquals("Magic2", ground46.explosionLibraryKey)

        val mon21 = DelphiMagicDispatchTable.resolve(13, 32)!!
        assertEquals("Mon21", mon21.libraryKey)
        assertEquals(3580, mon21.initialFrameBase)
        assertEquals(20, mon21.initialFrameCount)
        assertEquals(20, mon21.frameTimeMs)
        assertEquals(3, mon21.light)

        val mon22 = DelphiMagicDispatchTable.resolve(13, 37)!!
        assertEquals("Mon22", mon22.libraryKey)
        assertEquals(3520, mon22.initialFrameBase)
        assertEquals(5, mon22.light)
        assertEquals(20, mon22.initialFrameCount)
    }

    @Test
    fun preservesExplicitNoEffectAndProjectileRouting() {
        assertEquals(
            DelphiMagicRuntimeKind.NO_EFFECT,
            DelphiMagicDispatchTable.resolve(4, 123)!!.runtimeKind
        )
        assertEquals(
            DelphiMagicTargetMode.PROJECTILE_TRACK_ACTOR,
            DelphiMagicDispatchTable.resolve(15, 2)!!.targetMode
        )
        assertNull(DelphiMagicDispatchTable.resolve(8, 11))
        assertNull(DelphiMagicDispatchTable.resolve(13, 31))
        assertNull(DelphiMagicDispatchTable.resolve(999, 1))
        assertNull(DelphiMagicDispatchTable.resolve(5, -1))
    }
}
