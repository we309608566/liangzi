package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonsterDeathEffectResolverTest {
    @Test
    fun resolvesExplosionSpiderEffectFromActDieDuration() {
        val die = MonsterActionSpec(start = 80, frame = 10, skip = 0, ftimeMs = 80L, useTick = 0)
        val resolved = MonsterDeathEffectResolver.resolve(36, die)!!
        assertEquals(36, resolved.actorRace)
        assertEquals(MagicLibrary.MONSTER14, resolved.effect.library)
        assertEquals(730, resolved.effect.frameStart)
        assertEquals(10, resolved.effect.frameCount)
        assertEquals(80L, resolved.effect.frameTimeMs)
        assertEquals(0, resolved.effect.drawOffsetX)
        assertEquals(0, resolved.effect.drawOffsetY)
        assertEquals(true, resolved.effect.alphaBlend)
        assertEquals(ActionSource.ORIGINAL_CLIENT_SOURCE, resolved.effect.source)
        assertEquals(740, resolved.effect.frameStart + resolved.effect.frameCount)
    }

    @Test
    fun resolvesFlyingSpiderEffectWithOriginalTileCenterOffset() {
        val die = MonsterActionSpec(start = 260, frame = 10, skip = 0, ftimeMs = 140L, useTick = 0)
        val resolved = MonsterDeathEffectResolver.resolve(37, die)!!
        assertEquals(37, resolved.actorRace)
        assertEquals(MagicLibrary.MONSTER12, resolved.effect.library)
        assertEquals(1420, resolved.effect.frameStart)
        assertEquals(20, resolved.effect.frameCount)
        assertEquals(140L, resolved.effect.frameTimeMs)
        assertEquals(-24, resolved.effect.drawOffsetX)
        assertEquals(-16, resolved.effect.drawOffsetY)
        assertEquals(1440, resolved.effect.frameStart + resolved.effect.frameCount)
    }

    @Test
    fun doesNotInventDeathEffectsForOtherRacesOrMissingActionTiming() {
        val die = MonsterActionSpec(start = 0, frame = 10, skip = 0, ftimeMs = 120L, useTick = 0)
        assertNull(MonsterDeathEffectResolver.resolve(35, die))
        assertNull(MonsterDeathEffectResolver.resolve(36, null))
        assertNull(MonsterDeathEffectResolver.resolve(37, die.copy(frame = 0)))
        assertNull(MonsterDeathEffectResolver.resolve(37, die.copy(ftimeMs = 0L)))
    }
}
