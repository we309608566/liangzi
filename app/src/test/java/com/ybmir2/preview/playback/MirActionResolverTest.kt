package com.ybmir2.preview.playback

import com.ybmir2.preview.engine.scheduler.PreviewAction
import org.junit.Assert.*
import org.junit.Test

class MirActionResolverTest {
    private val key = MirActionLookupKey(120, PreviewAction.IDLE, 2)
    private val evidence = ActionTableEvidence("client/action_lookup.json", "a".repeat(64), "$.entries[0]", true)

    @Test fun missingEntryIsBlockedRatherThanGuessed() {
        val resolver = MirActionResolver(MirActionTable { null })
        assertTrue(resolver.resolve(key, 14400) is MirActionResolver.Resolution.Blocked)
    }

    @Test fun lookupUsesAppearanceActionAndDirectionTogether() {
        var requested: MirActionLookupKey? = null
        val resolver = MirActionResolver(MirActionTable { requested = it; validEntry() })
        assertTrue(resolver.resolve(key, 14400) is MirActionResolver.Resolution.Resolved)
        assertEquals(key, requested)
    }

    @Test fun unverifiedEntryIsBlocked() {
        val resolver = MirActionResolver(MirActionTable { validEntry().copy(evidence = evidence.copy(verified = false)) })
        assertTrue(resolver.resolve(key, 14400) is MirActionResolver.Resolution.Blocked)
    }

    @Test fun everyExplicitFrameMustFitWilRange() {
        val resolver = MirActionResolver(MirActionTable { validEntry() })
        assertTrue(resolver.resolve(key, 39) is MirActionResolver.Resolution.Blocked)
        assertTrue(resolver.resolve(key, 40) is MirActionResolver.Resolution.Resolved)
    }

    @Test fun preservesNonContiguousFrameIndicesAndTableTiming() {
        val resolver = MirActionResolver(MirActionTable { validEntry() })
        val result = resolver.resolve(key, 14400) as MirActionResolver.Resolution.Resolved
        assertEquals(listOf(0, 7, 3, 39), result.action.spec.frameIndices)
        assertEquals(80, result.action.spec.frameDelayMs)
        assertTrue(result.action.spec.loop)
    }

    private fun validEntry() = MirActionTableEntry(
        wilName = "Hum.wil",
        frameIndices = listOf(0, 7, 3, 39),
        tickMs = 80,
        loop = true,
        blendMode = 0,
        layer = 1,
        hotspotOffsetX = 0,
        hotspotOffsetY = 0,
        evidence = evidence
    )
}
