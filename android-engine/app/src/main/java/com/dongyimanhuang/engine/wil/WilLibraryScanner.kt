package com.dongyimanhuang.engine.wil

import java.io.File
import java.util.Locale

data class WilLibraryEntry(val stem: String, val wilFile: File, val wixFile: File)

/** Scans the documented /mir2/data resource root, pairing WIL/WIX by basename. */
class WilLibraryScanner(private val rootPath: String) {
    fun scan(): List<WilLibraryEntry> {
        val data = File(rootPath, "data")
        if (!data.isDirectory) return emptyList()
        val entries = mutableListOf<WilLibraryEntry>()
        data.walkTopDown().forEach { file ->
            if (!file.isFile || !file.extension.equals("wil", true)) return@forEach
            val wix = file.parentFile?.listFiles()?.firstOrNull {
                it.isFile && it.extension.equals("wix", true) &&
                    it.nameWithoutExtension.equals(file.nameWithoutExtension, true)
            } ?: return@forEach
            entries += WilLibraryEntry(file.nameWithoutExtension, file, wix)
        }
        return entries.sortedBy { it.wilFile.absolutePath.lowercase(Locale.ROOT) }
    }

    fun findUnique(lib: String): WilLibraryEntry? {
        val matches = scan().filter { it.stem.equals(lib, true) }
        require(matches.size <= 1) {
            "Ambiguous library '$lib': " + matches.joinToString { it.wilFile.absolutePath }
        }
        return matches.singleOrNull()
    }
}
