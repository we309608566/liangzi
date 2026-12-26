package com.dongyimanhuang.engine.wil

import java.io.File
import java.util.Locale

data class WilLibraryEntry(val stem: String, val wilFile: File, val wixFile: File)

/** Enumerates real WIL/WIX pairs under <root>/Data, pairing in the same folder. */
class WilLibraryScanner(private val rootPath: String) {
    fun scan(): List<WilLibraryEntry> {
        val dataRoot = File(rootPath, "Data")
        if (!dataRoot.isDirectory) return emptyList()
        val result = mutableListOf<WilLibraryEntry>()
        dataRoot.walkTopDown().onEnter { it.depth <= 16 }.forEach { wil ->
            if (!wil.isFile || !wil.extension.equals("wil", ignoreCase = true)) return@forEach
            val expectedWix = wil.nameWithoutExtension + ".wix"
            val wix = wil.parentFile?.listFiles()?.firstOrNull {
                it.isFile && it.name.equals(expectedWix, ignoreCase = true)
            } ?: return@forEach
            result += WilLibraryEntry(wil.nameWithoutExtension, wil, wix)
        }
        return result.sortedWith(
            compareBy<WilLibraryEntry> { it.stem.lowercase(Locale.ROOT) }
                .thenBy { it.wilFile.absolutePath.lowercase(Locale.ROOT) }
        )
    }
}
