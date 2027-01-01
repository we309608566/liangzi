package com.mir2.preview

import java.util.Locale
import java.util.LinkedHashMap

/**
 * Server-side Monster.DB record projected into a preview-list item.
 * Unknown fields remain in rawFields; absent values stay null rather than being guessed.
 */
data class EntityItem(
    val recordIndex: Int,
    val name: String?,
    val race: Int?,
    val raceImg: Int?,
    val appearance: Int?,
    val level: Int?,
    val rawFields: Map<String, String?>
) {
    companion object {
        fun fromParadoxRow(recordIndex: Int, row: Map<String, String?>): EntityItem =
            fromRecord(recordIndex, row)

        fun fromDbfRow(recordIndex: Int, row: Map<String, String?>): EntityItem =
            fromRecord(recordIndex, row)

        private fun fromRecord(recordIndex: Int, row: Map<String, String?>): EntityItem {
            val normalized = row.entries.associateBy { it.key.trim().lowercase(Locale.ROOT) }
            fun raw(name: String): String? = normalized[name.lowercase(Locale.ROOT)]
                ?.value?.trim()?.takeIf { it.isNotEmpty() }
            fun integer(name: String): Int? = raw(name)?.toIntOrNull()

            return EntityItem(
                recordIndex = recordIndex,
                name = raw("Name"),
                race = integer("Race"),
                raceImg = integer("RaceImg"),
                appearance = integer("Appr"),
                level = integer("Lvl"),
                rawFields = LinkedHashMap(row)
            )
        }
    }
}
