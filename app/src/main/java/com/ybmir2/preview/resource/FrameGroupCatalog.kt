package com.ybmir2.preview.resource

import java.util.Locale

/**
 * Resolves groups from the user-defined five-, six-, or seven-column user-defined anim_group.csv format.
 * Generated groups are navigation conveniences, not original game action mappings.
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
            val parsed = runCatching { parseCsv(csvText.removePrefix("\uFEFF"), counts) }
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
        var firstDataRow = true
        text.lineSequence().forEachIndexed { lineIndex, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val columns = parseLine(line, lineIndex + 1)
            if (firstDataRow && columns.firstOrNull()?.equals("groupName", true) == true) {
                firstDataRow = false
                return@forEachIndexed
            }
            firstDataRow = false
            require(columns.size in 5..7) {
                "line ${lineIndex + 1}: expected 5, 6, or 7 columns"
            }
            val groupName = columns[0].trim()
            require(groupName.isNotBlank()) { "line ${lineIndex + 1}: empty group name" }
            val wilName = normalizeWil(columns[1])
            val frameLimit = frameCounts[wilName]
                ?: error("line ${lineIndex + 1}: WIL not found: ${columns[1]}")
            val start = columns[2].trim().toIntOrNull()
                ?: error("line ${lineIndex + 1}: invalid startFrame")
            val count = columns[3].trim().toIntOrNull()
                ?: error("line ${lineIndex + 1}: invalid frameCount")
            val interval = columns[4].trim().toIntOrNull()
                ?: error("line ${lineIndex + 1}: invalid intervalMs")
            require(start >= 0 && count > 0) { "line ${lineIndex + 1}: invalid frame range" }
            val end = Math.addExact(start, count)
            require(end <= frameLimit) {
                "line ${lineIndex + 1}: frame range $start..<$end exceeds $wilName count $frameLimit"
            }
            require(interval > 0) { "line ${lineIndex + 1}: intervalMs must be positive" }
            val layer = if (columns.size >= 6) {
                columns[5].trim().toIntOrNull()
                    ?: error("line ${lineIndex + 1}: invalid layerOrdinal")
            } else 0
            require(layer >= 0) { "line ${lineIndex + 1}: layerOrdinal must be non-negative" }
            val playMode = if (columns.size >= 7) {
                when (columns[6].trim().lowercase(Locale.ROOT)) {
                    "loop" -> FramePlayMode.LOOP
                    "once" -> FramePlayMode.ONCE
                    else -> error("line ${lineIndex + 1}: playMode must be loop or once")
                }
            } else FramePlayMode.LOOP
            result += FrameGroupDef(result.size, groupName, wilName, start, count, interval, layer, playMode)
        }
        return result
    }

    /** Parses one physical CSV row, including quoted commas and doubled quote escapes. */
    internal fun parseLine(line: String, lineNumber: Int): List<String> {
        val fields = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var closedQuote = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                quoted && char == '"' && index + 1 < line.length && line[index + 1] == '"' -> {
                    field.append('"')
                    index++
                }
                char == '"' && !quoted && field.isEmpty() && !closedQuote -> quoted = true
                char == '"' && quoted -> {
                    quoted = false
                    closedQuote = true
                }
                char == ',' && !quoted -> {
                    fields += field.toString()
                    field.setLength(0)
                    closedQuote = false
                }
                closedQuote && !char.isWhitespace() ->
                    error("line $lineNumber: unexpected character after closing quote")
                else -> field.append(char)
            }
            index++
        }
        require(!quoted) { "line $lineNumber: unterminated quoted field" }
        fields += field.toString()
        return fields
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
