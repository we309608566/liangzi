package com.ybmir2.preview.logic

import java.util.Locale

data class WilAsset(val wilName: String, val hasWixIndex: Boolean)

/** Pure filename pairing shared by SAF discovery and JVM unit tests. */
object WilAssetPairing {
    fun pair(displayNames: Iterable<String>): List<WilAsset> {
        // A case-insensitive key must identify exactly one document. Ambiguous variants
        // are excluded rather than silently selecting whichever cursor row arrived last.
        val grouped = displayNames.asSequence()
            .filter { it.isNotBlank() }
            .groupBy { it.lowercase(Locale.ROOT) }
        val uniqueNames = grouped.mapNotNull { (key, variants) ->
            if (variants.size == 1) key to variants.single() else null
        }.toMap()

        return uniqueNames.keys.asSequence()
            .filter { it.endsWith(".wil") }
            .map { wilLower ->
                WilAsset(
                    uniqueNames.getValue(wilLower),
                    uniqueNames.containsKey(wilLower.removeSuffix(".wil") + ".wix")
                )
            }
            .sortedBy { it.wilName.lowercase(Locale.ROOT) }
            .toList()
    }
}
