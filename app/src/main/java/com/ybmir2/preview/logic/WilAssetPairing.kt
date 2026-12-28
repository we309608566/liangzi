package com.ybmir2.preview.logic

import java.util.Locale

data class WilAsset(val wilName: String, val hasWixIndex: Boolean)

/** Pure filename pairing shared by SAF discovery and JVM unit tests. */
object WilAssetPairing {
    fun pair(displayNames: Iterable<String>): List<WilAsset> {
        val names = displayNames.mapNotNull { name ->
            name.takeIf { it.isNotBlank() }?.let { it.lowercase(Locale.ROOT) to it }
        }.toMap()
        return names.keys.asSequence()
            .filter { it.endsWith(".wil") }
            .map { wilLower ->
                WilAsset(names.getValue(wilLower), names.containsKey(wilLower.removeSuffix(".wil") + ".wix"))
            }
            .sortedBy { it.wilName.lowercase(Locale.ROOT) }
            .toList()
    }
}
