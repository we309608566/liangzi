package com.ybmir2.preview.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AnimationGroupConfigParserTest {
    @Test fun parsesExplicitGroupsAndIgnoresBlankOrCommentLines() {
        val catalog = AnimationGroupConfigParser.parse(
            """
            # id|duration-ms|loop|frame-indices
            walk-east|120|false|8, 3, 19

            walk-west|95|true|19,3,8
            """.trimIndent(),
            frameIndexCount = 30
        )
        assertEquals(2, catalog.groups.size)
        assertEquals(listOf(8, 3, 19), catalog.frameIndicesForGroup(0))
        assertEquals(120L, catalog.groups[0].frameDurationMs)
        assertEquals(false, catalog.groups[0].loop)
        assertEquals(true, catalog.groups[1].loop)
    }

    @Test fun rejectsMissingFieldsInvalidBooleansAndInvalidNumbers() {
        assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupConfigParser.parse("walk|100|true", 10)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupConfigParser.parse("walk|100|yes|1,2", 10)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupConfigParser.parse("walk|fast|true|1,2", 10)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupConfigParser.parse("walk|100|true|1,x", 10)
        }
    }

    @Test fun rejectsOutOfRangeFrameReferences() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupConfigParser.parse("walk|100|true|0,10", 10)
        }
        assertEquals(true, error.message!!.contains("outside the opened WIX index"))
    }

    @Test fun rejectsConfigurationLargerThanOneMiB() {
        val oversized = "#".padEnd(AnimationGroupConfigParser.MAX_CONFIG_CHARS + 1, 'x')
        assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupConfigParser.parse(oversized, 1)
        }
    }

    @Test fun rejectsTooManyGroups() {
        val oversized = (0..AnimationGroupConfigParser.MAX_GROUPS)
            .joinToString("\\n") { "g$it|100|false|0" }
        assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupConfigParser.parse(oversized, 1)
        }
    }

    @Test fun rejectsTooManyFramesInOneGroup() {
        val indices = (0..AnimationGroupConfigParser.MAX_FRAMES_PER_GROUP).joinToString(",")
        assertThrows(IllegalArgumentException::class.java) {
            AnimationGroupConfigParser.parse("large|100|false|$indices", AnimationGroupConfigParser.MAX_FRAMES_PER_GROUP + 1)
        }
    }
}
