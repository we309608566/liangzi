package com.ybmir2.preview.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MirActionResolverTest {
    private val evidence = ActionTableEvidence(
        sourcePath = "client/action-table.ini",
        sha256 = "a".repeat(64),
        locator = "[Hum] idle",
        verified = true
    )

    @Test
    fun missingEntryIsBlockedRatherThanGuessed() {
        val resolver = MirActionResolver(MirActionTable { null })
        val result = resolver.resolve("Hum.Idle", 14400)
        assertTrue(result is MirActionResolver.Resolution.Blocked)
    }

    @Test
    fun unverifiedEntryIsBlocked() {
        val entry = validEntry().copy(evidence = evidence.copy(verified = false))
        val resolver = MirActionResolver(MirActionTable { entry })
        assertTrue(resolver.resolve("Hum.Idle", 14400) is MirActionResolver.Resolution.Blocked)
    }

    @Test
    fun frameRangeMustFitEveryDirectionAndSkip() {
        val resolver = MirActionResolver(MirActionTable { validEntry() })
        assertTrue(resolver.resolve("Hum.Idle", 39) is MirActionResolver.Resolution.Blocked)
    }

    @Test
    fun verifiedEntryProducesExplicitActionSpec() {
        val resolver = MirActionResolver(MirActionTable { validEntry() })
        val result = resolver.resolve("Hum.Idle", 40)
        assertTrue(result is MirActionResolver.Resolution.Resolved)
        val action = (result as MirActionResolver.Resolution.Resolved).action
        assertEquals(0, action.spec.startRawIndex)
        assertEquals(4, action.spec.frameCount)
        assertEquals(1, action.spec.skip)
        assertEquals(8, action.spec.directionCount)
        assertEquals(80, action.spec.frameDelayMs)
        assertEquals("Hum.wil", action.wilName)
    }

    private fun validEntry() = MirActionTableEntry(
        wilName = "Hum.wil",
        startRawIndex = 0,
        frameCount = 4,
        skip = 1,
        directionCount = 8,
        frameDelayMs = 80,
        loop = true,
        blendMode = 0,
        layer = 1,
        hotspotOffsetX = 0,
        hotspotOffsetY = 0,
        evidence = evidence
    )
}
