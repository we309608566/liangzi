package com.mir2.preview

import java.io.File
import java.util.Locale

/** Pairs direct Data WIL/WIX files without choosing arbitrarily among case-insensitive duplicates. */
object WilWixLibraryScanner {
    data class LibraryPair(val name: String, val wil: File, val wix: File)
    data class ScanResult(
        val pairs: List<LibraryPair>,
        /** Base names with missing or multiple WIL/WIX candidates. */
        val skippedBases: List<String>
    )

    fun scan(directory: File): ScanResult {
        if (!directory.isDirectory) return ScanResult(emptyList(), emptyList())
        val files = directory.listFiles()?.filter { it.isFile }.orEmpty()
        val wilByBase = files.filter { it.extension.equals("wil", true) }
            .groupBy { it.nameWithoutExtension.lowercase(Locale.ROOT) }
        val wixByBase = files.filter { it.extension.equals("wix", true) }
            .groupBy { it.nameWithoutExtension.lowercase(Locale.ROOT) }
        val bases = (wilByBase.keys + wixByBase.keys).distinct().sorted()
        val pairs = bases.mapNotNull { base ->
            val wils = wilByBase[base].orEmpty()
            val wixes = wixByBase[base].orEmpty()
            if (wils.size != 1 || wixes.size != 1) return@mapNotNull null
            LibraryPair(wils.single().nameWithoutExtension, wils.single(), wixes.single())
        }.sortedBy { it.name.lowercase(Locale.ROOT) }
        val skipped = bases.filter { base ->
            wilByBase[base].orEmpty().size != 1 || wixByBase[base].orEmpty().size != 1
        }
        return ScanResult(pairs, skipped)
    }
}
