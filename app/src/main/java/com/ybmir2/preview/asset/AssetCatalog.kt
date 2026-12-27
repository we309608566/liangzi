package com.ybmir2.preview.asset

import java.io.File

/** Scans only the documented Data directory and never guesses animation mappings. */
class AssetCatalog(private val root: File = File("/storage/emulated/0/mir2/Data")) {
    data class LibraryPair(val name: String, val wil: File, val wix: File)

    fun scan(): List<LibraryPair> {
        if (!root.isDirectory) return emptyList()
        val files = root.listFiles()?.filter { it.isFile } ?: return emptyList()
        val byStem = files.groupBy { it.nameWithoutExtension.lowercase() }
        return byStem.mapNotNull { (stem, entries) ->
            val wil = entries.firstOrNull { it.extension.equals("wil", true) }
            val wix = entries.firstOrNull { it.extension.equals("wix", true) }
            if (wil != null && wix != null) LibraryPair(stem, wil, wix) else null
        }.sortedBy { it.name }
    }
}
