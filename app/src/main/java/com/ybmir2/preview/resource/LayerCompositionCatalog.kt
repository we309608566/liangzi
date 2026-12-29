package com.ybmir2.preview.resource

import java.util.Locale

/**
 * Explicit, user-authored composition declarations.
 *
 * CSV schema: compositionName,wilName,groupName
 * A composition is frame-synchronous: all referenced groups must have equal
 * frame counts and frame intervals. No composition is inferred from WIL names.
 */
object LayerCompositionCatalog {
    data class Composition(
        val name: String,
        val members: List<FrameGroupDef>
    )

    data class Result(
        val compositions: List<Composition>,
        val usedExternalCsv: Boolean,
        val warning: String? = null
    )

    fun load(csvText: String?, groups: List<FrameGroupDef>): Result {
        if (csvText.isNullOrBlank()) {
            return Result(emptyList(), false,
                if (csvText == null) "anim_layer_set.csv not found" else "anim_layer_set.csv is empty")
        }
        return runCatching {
            val byIdentity = groups.groupBy { identity(it.wilKey, it.name) }
            val compositions = linkedMapOf<String, MutableList<FrameGroupDef>>()
            var firstDataRow = true
            csvText.removePrefix("\uFEFF").lineSequence().forEachIndexed { index, raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
                val columns = FrameGroupCatalog.parseLine(line, index + 1)
                if (firstDataRow && columns.firstOrNull()?.equals("compositionName", true) == true) {
                    firstDataRow = false
                    return@forEachIndexed
                }
                firstDataRow = false
                require(columns.size == 3) {
                    "line ${index + 1}: expected compositionName,wilName,groupName"
                }
                val compositionName = columns[0].trim()
                require(compositionName.isNotBlank()) { "line ${index + 1}: empty composition name" }
                val wilName = normalizeWil(columns[1])
                val groupName = columns[2].trim()
                require(groupName.isNotBlank()) { "line ${index + 1}: empty group name" }
                val matches = byIdentity[identity(wilName, groupName)].orEmpty()
                require(matches.size == 1) {
                    "line ${index + 1}: group reference must match exactly one anim_group.csv row: $wilName / $groupName"
                }
                val member = matches.single()
                val members = compositions.getOrPut(compositionName) { mutableListOf() }
                require(members.none { it.index == member.index }) {
                    "line ${index + 1}: duplicate group in composition $compositionName"
                }
                members += member
            }
            val result = compositions.map { (name, members) ->
                require(members.size >= 2) { "composition $name must contain at least two groups" }
                val first = members.first()
                require(members.all {
                    it.totalFrame == first.totalFrame && it.intervalMs == first.intervalMs
                }) {
                    "composition $name is not frame-synchronous: frame counts and intervals must match"
                }
                Composition(name, members.sortedWith(compareBy<FrameGroupDef> { it.layer }.thenBy { it.index }))
            }
            Result(result, result.isNotEmpty(),
                if (result.isEmpty()) "anim_layer_set.csv contains no compositions" else null)
        }.getOrElse {
            Result(emptyList(), false, "anim_layer_set.csv ignored: ${it.message}")
        }
    }

    private fun identity(wilName: String, groupName: String): String =
        normalizeWil(wilName) + "\u0000" + groupName

    private fun normalizeWil(name: String): String {
        val base = name.trim().substringAfterLast('/').substringAfterLast('\\')
        require(base.isNotBlank() && base.lowercase(Locale.ROOT).endsWith(".wil")) {
            "expected a WIL filename: $name"
        }
        return base.lowercase(Locale.ROOT)
    }
}
