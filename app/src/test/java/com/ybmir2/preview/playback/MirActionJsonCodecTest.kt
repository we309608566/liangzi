package com.ybmir2.preview.playback

import com.ybmir2.preview.engine.scheduler.PreviewAction
import org.junit.Assert.*
import org.junit.Test

class MirActionJsonCodecTest {
    @Test fun importsExplicitNonContiguousFramesAndEvidence() {
        val imported = MirActionJsonCodec.parse(validJson())
        assertEquals(1, imported.entryCount)
        val key = MirActionLookupKey(120, PreviewAction.WALK, 3)
        val entry = imported.table.find(key)!!
        assertEquals("Hum.wil", entry.wilName)
        assertEquals(listOf(4, 12, 7, 25), entry.frameIndices)
        assertEquals(90, entry.tickMs)
        assertTrue(entry.evidence.verified)
    }

    @Test fun emptyTableIsAValidUnconfiguredState() {
        val imported = MirActionJsonCodec.parse("""{"schemaVersion":1,"entries":[]}""")
        assertEquals(0, imported.entryCount)
        assertNull(imported.table.find(MirActionLookupKey(1, PreviewAction.IDLE, 0)))
    }

    @Test fun duplicateLookupKeyIsRejected() {
        val one = validEntry()
        val duplicate = one
        val json = """{"schemaVersion":1,"entries":[$one,$duplicate]}"""
        assertThrows(IllegalArgumentException::class.java) { MirActionJsonCodec.parse(json) }
    }

    @Test fun rejectsUnknownFieldsAndUnsupportedSchema() {
        assertThrows(IllegalArgumentException::class.java) {
            MirActionJsonCodec.parse("""{"schemaVersion":1,"entries":[],"guess":true}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            MirActionJsonCodec.parse("""{"schemaVersion":2,"entries":[]}""")
        }
    }

    @Test fun rejectsDuplicateObjectPropertiesAndNonIntegerFields() {
        val duplicatedProperty = validEntry().replace("\"appr\":120", "\"appr\":120,\"appr\":121")
        assertThrows(IllegalArgumentException::class.java) {
            MirActionJsonCodec.parse("""{"schemaVersion":1,"entries":[$duplicatedProperty]}""")
        }
        val fractionalFrame = validEntry().replace("[4,12,7,25]", "[4,12.5,7,25]")
        assertThrows(IllegalArgumentException::class.java) {
            MirActionJsonCodec.parse("""{"schemaVersion":1,"entries":[$fractionalFrame]}""")
        }
    }

    @Test fun rejectsPathTraversalAndInvalidFrameNumbers() {
        val badPath = validEntry().replace("Hum.wil", "../Hum.wil")
        assertThrows(IllegalArgumentException::class.java) {
            MirActionJsonCodec.parse("""{"schemaVersion":1,"entries":[$badPath]}""")
        }
        val badFrame = validEntry().replace("[4,12,7,25]", "[4,-1,7,25]")
        assertThrows(IllegalArgumentException::class.java) {
            MirActionJsonCodec.parse("""{"schemaVersion":1,"entries":[$badFrame]}""")
        }
    }

    @Test fun rejectsExcessiveJsonNestingDepthInsideKnownEntry() {
        val nestedArrays = "[".repeat(70) + "0" + "]".repeat(70)
        val nestedObjects = """{"a":""".repeat(70) + "0" + "}".repeat(70)
        for (nested in listOf(nestedArrays, nestedObjects)) {
            val entry = validEntry().replace(
                "\"verified\":true}",
                "\"verified\":true,\"extra\":$nested}"
            )
            val json = """{"schemaVersion":1,"entries":[$entry]}"""
            val error = assertThrows(IllegalArgumentException::class.java) {
                MirActionJsonCodec.parse(json)
            }
            assertTrue(error.message.orEmpty().contains("嵌套层级"))
        }
    }

    @Test fun unverifiedEvidenceRemainsBlockedByResolver() {
        val json = validJson().replace("\"verified\":true", "\"verified\":false")
        val imported = MirActionJsonCodec.parse(json)
        val resolver = MirActionResolver(imported.table)
        assertTrue(
            resolver.resolve(MirActionLookupKey(120, PreviewAction.WALK, 3), 100)
                is MirActionResolver.Resolution.Blocked
        )
    }

    private fun validJson() = """{"schemaVersion":1,"entries":[${validEntry()}]}"""
    private fun validEntry() = """{"appr":120,"actionType":"WALK","direction":3,"wilName":"Hum.wil","frameIndices":[4,12,7,25],"tickMs":90,"loop":true,"blendMode":1,"layer":2,"hotspotOffsetX":-1,"hotspotOffsetY":4,"evidence":{"sourcePath":"client/action.ini","sha256":"${"a".repeat(64)}","locator":"[Hum] WALK dir=3","verified":true}}"""
}
