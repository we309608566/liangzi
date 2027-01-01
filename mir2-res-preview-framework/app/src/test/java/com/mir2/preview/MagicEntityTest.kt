package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MagicEntityTest {
    @Test
    fun resolvesOriginalFixedPositionMagicEffectCallSites() {
        val spike = FixedMagicEffectResolver.resolveClMainType(0)!!
        assertEquals(MagicLibrary.MONSTER14, spike.library)
        assertEquals(410, spike.frameStart)
        assertEquals(6, spike.frameCount)
        assertEquals(120L, spike.frameTimeMs)
        assertEquals(false, spike.alphaBlend)
        assertEquals(ActionSource.ORIGINAL_CLIENT_SOURCE, spike.source)
        assertEquals(-24, spike.drawOffsetX)
        assertEquals(-16, spike.drawOffsetY)

        val spikeSecond = FixedMagicEffectResolver.resolveClMainType(1)!!
        assertEquals(MagicLibrary.MONSTER14, spikeSecond.library)
        assertEquals(410, spikeSecond.frameStart)
        assertEquals(6, spikeSecond.frameCount)
        assertEquals(120L, spikeSecond.frameTimeMs)

        val magic2 = FixedMagicEffectResolver.resolveClMainType(2)!!
        assertEquals(MagicLibrary.MAGIC2, magic2.library)
        assertEquals(670, magic2.frameStart)
        assertEquals(10, magic2.frameCount)
        assertEquals(150L, magic2.frameTimeMs)
        assertEquals(-24, magic2.drawOffsetX)
        assertEquals(-16, magic2.drawOffsetY)

        val magic2Second = FixedMagicEffectResolver.resolveClMainType(3)!!
        assertEquals(MagicLibrary.MAGIC2, magic2Second.library)
        assertEquals(690, magic2Second.frameStart)
        assertEquals(10, magic2Second.frameCount)
        assertEquals(150L, magic2Second.frameTimeMs)
        assertEquals(-24, magic2Second.drawOffsetX)
        assertEquals(-16, magic2Second.drawOffsetY)
        assertEquals(MagicLibrary.MONSTER14, spikeSecond.library)
        assertEquals(ActionSource.ORIGINAL_CLIENT_SOURCE, magic2.source)
        assertNull(FixedMagicEffectResolver.resolveClMainType(4))
    }

    @Test
    fun fixedMagicEntityAdvancesByElapsedTimeAndStopsAfterOneShot() {
        val spec = FixedMagicEffectResolver.resolveClMainType(2)!!
        val entity = MagicEntity(spec, mapX = 30, mapY = 45, startTimeMs = 1000L)
        assertNull(entity.frameIndexAt(999L))
        assertEquals(670, entity.frameIndexAt(1000L))
        assertEquals(670, entity.frameIndexAt(1149L))
        assertEquals(670, entity.frameIndexAt(1150L))
        assertEquals(671, entity.frameIndexAt(1151L))
        assertEquals(671, entity.frameIndexAt(1301L))
        assertEquals(672, entity.frameIndexAt(1302L))
        var now = 1302L
        for (expected in 673..679) {
            now += 151L
            assertEquals(expected, entity.frameIndexAt(now))
        }
        now += 151L
        assertNull(entity.frameIndexAt(now))
        assertEquals(30, entity.mapX)
        assertEquals(45, entity.mapY)
    }

    @Test
    fun appliesPreviewSpeedWithoutChangingOriginalEffectDefinition() {
        val spec = FixedMagicEffectSpec(
            library = MagicLibrary.MAGIC2,
            frameStart = 100,
            frameCount = 3,
            frameTimeMs = 20L,
            alphaBlend = false,
            source = ActionSource.ORIGINAL_CLIENT_SOURCE
        )
        val fast = MagicEntity(spec, 0, 0, 1000L)
        assertEquals(100, fast.frameIndexAt(1000L, 2.0f))
        assertEquals(100, fast.frameIndexAt(1010L, 2.0f))
        assertEquals(101, fast.frameIndexAt(1011L, 2.0f))

        val slow = MagicEntity(spec, 0, 0, 1000L)
        assertEquals(100, slow.frameIndexAt(1040L, 0.5f))
        assertEquals(101, slow.frameIndexAt(1041L, 0.5f))
        assertNull(slow.frameIndexAt(1042L, 0.0f))
        assertEquals(20L, spec.frameTimeMs)
    }

    @Test
    fun originalMonsterDeathEffectKeepsActorTimingAndBlendFlag() {
        val spec = FixedMagicEffectResolver.resolveMonsterDeath(80L)!!
        assertEquals(MagicLibrary.MONSTER12, spec.library)
        assertEquals(1420, spec.frameStart)
        assertEquals(20, spec.frameCount)
        assertEquals(80L, spec.frameTimeMs)
        assertEquals(true, spec.alphaBlend)
        assertEquals(-24, spec.drawOffsetX)
        assertEquals(-16, spec.drawOffsetY)
        assertNull(FixedMagicEffectResolver.resolveMonsterDeath(0L))
    }
}
