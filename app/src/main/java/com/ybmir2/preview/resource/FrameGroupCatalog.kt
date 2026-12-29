package com.ybmir2.preview.resource

import java.util.Locale

/**
 * Resolves animation groups from the documented five-column anim_group.csv format.
 *
 * CSV columns: groupName,wilName,startFrame,frameCount,intervalMs
 * If the file is absent or invalid, contiguous preview-only groups are generated.
 * Generated groups are navigation conveniences, not claims about original game actions.
 */
object FrameGroupCatalog {
    data class Result(
        val groups: List<FrameGroupDef>,
        val usedExternalCsv: Boolean,
        val warning: String? = null
    )

    fun load(
        csvText: String?,
        frameCountsByWil: Map<String, Int>,
        generatedGroupSize: Int = 12,
        generatedIntervalMs: Int = 120
    ): Result {
        require(generatedGroupSize > 0)
        require(generatedIntervalMs > 0)
        val counts = frameCountsByWil.entries.associate { (name, count) ->
            require(count >= 0) { "negative frame count for $name" }
            normalizeWil(name) to count
        }
        if (!csvText.isNullOrBlank()) {
            val parsed = runCatching { parseCsv(csvText, counts) }
            if (parsed.isSuccess) {
                val groups = parsed.getOrThrow()
                if (groups.isNotEmpty()) return Result(groups, true)
            }
            val reason = parsed.exceptionOrNull()?.message ?: "CSV contains no groups"
            return Result(generate(counts, generatedGroupSize, generatedIntervalMs), false,
                "anim_group.csv ignored: $reason; generated preview groups instead")
        }
        return Result(generate(counts, generatedGroupSize, generatedIntervalMs), false,
            if (csvText == null) "anim_group.csv not found; generated preview groups"
            else "anim_group.csv is empty; generated preview groups")
    }

    private fun parseCsv(text: String, frameCounts: Map<String, Int>): List<FrameGroupDef> {
        val result = mutableListOf<FrameGroupDef>()
        text.lineSequence().forEachIndexed { lineIndex, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val columns = line.split(',').map(String::trim)
            if (lineIndex == 0 && columns.firstOrNull()?.equals("groupName", true) == true) {
                return@forEachIndexed
            }
            require(columns.size == 5) { "line ${lineIndex + 1}: expected 5 columns" }
            val groupName = columns[0]
            require(groupName.isNotBlank()) { "line ${lineIndex + 1}: empty group name" }
            val wilName = normalizeWil(columns[1])
            val frameLimit = frameCounts[wilName]
                ?: error("line ${lineIndex + 1}: WIL not found: ${columns[1]}")
            val start = columns[2].toIntOrNull()
                ?: error("line ${lineIndex + 1}: invalid startFrame")
            val count = columns[3].toIntOrNull()
                ?: error("line ${lineIndex + 1}: invalid frameCount")
            val interval = columns[4].toIntOrNull()
                ?: error("line ${lineIndex + 1}: invalid intervalMs")
            require(start >= 0 && count > 0) { "line ${lineIndex + 1}: invalid frame range" }
            val end = Math.addExact(start, count)
            require(end <= frameLimit) {
                "line ${lineIndex + 1}: frame range $start..<$end exceeds $wilName count $frameLimit"
            }
            require(interval > 0) { "line ${lineIndex + 1}: intervalMs must be positive" }
            result += FrameGroupDef(result.size, groupName, wilName, start, count, interval, 0)
        }
        return result
    }

    private fun generate(
        frameCounts: Map<String, Int>,
        groupSize: Int,
        intervalMs: Int
    ): List<FrameGroupDef> {
        val groups = mutableListOf<FrameGroupDef>()
        frameCounts.toSortedMap().forEach { (wilName, frameCount) ->
            var start = 0
            while (start < frameCount) {
                val count = minOf(groupSize, frameCount - start)
                groups += FrameGroupDef(
                    groups.size,
                    "${wilName.substringBeforeLast('.')} preview ${start / groupSize + 1}",
                    wilName,
                    start,
                    count,
                    intervalMs,
                    0
                )
                start = Math.addExact(start, count)
            }
        }
        return groups
    }

    private fun normalizeWil(name: String): String {
        val base = name.trim().substringAfterLast('/').substringAfterLast('\\')
        require(base.isNotBlank() && base.lowercase(Locale.ROOT).endsWith(".wil")) {
            "expected a WIL filename: $name"
        }
        require(base != "." && base != "..") { "invalid WIL filename: $name" }
        return base.lowercase(Locale.ROOT)
    }
}
