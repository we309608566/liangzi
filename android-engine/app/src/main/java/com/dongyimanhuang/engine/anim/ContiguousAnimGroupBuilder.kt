package com.dongyimanhuang.engine.anim

import com.dongyimanhuang.engine.wil.WilFrameInfo

/**
 * Builds one preview group for each contiguous run of valid native WIL records.
 *
 * A frame is valid when width and height are positive; offset is diagnostic data only.
 * A run boundary is established only by invalid dimensions or a missing index.
 * This deliberately does not claim that a metadata run is a semantic monster
 * action (idle/walk/attack/death); those action boundaries and loop flags must
 * come from verified configuration data.
 */
object ContiguousAnimGroupBuilder {
    fun build(
        library: String,
        rows: List<WilFrameInfo>,
        loop: Boolean = false
    ): List<AnimGroup> {
        if (rows.isEmpty()) return emptyList()

        val sorted = rows.sortedBy { it.index }
        val groups = mutableListOf<AnimGroup>()
        var segmentStart: WilFrameInfo? = null
        var previous: WilFrameInfo? = null

        fun flush() {
            val first = segmentStart ?: return
            val last = previous ?: return
            val length = last.index - first.index + 1
            if (length > 0) {
                groups += AnimGroup(
                    libFileName = library,
                    groupTitle = "$library 动作_${first.index}",
                    startFrameIndex = first.index,
                    frameCount = length,
                    isLoop = loop
                )
            }
            segmentStart = null
            previous = null
        }

        for (row in sorted) {
            val valid = row.width > 0 && row.height > 0
            if (!valid) {
                flush()
                continue
            }

            val last = previous
            if (last == null) {
                segmentStart = row
                previous = row
            } else if (row.index == last.index + 1) {
                previous = row
            } else {
                flush()
                segmentStart = row
                previous = row
            }
        }
        flush()
        return groups
    }
}
