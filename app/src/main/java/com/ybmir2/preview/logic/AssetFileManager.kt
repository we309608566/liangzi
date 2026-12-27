package com.ybmir2.preview.logic

import java.io.File
import java.util.Locale

data class WilLibrary(val name: String, val wil: File, val wix: File)

/**
 * Scans the canonical local game folder. Runtime WIL/WIX libraries are read
 * from mir2/Data; optional split equipment libraries remain supported under
 * mir2/Graphics/{Human,Weapon}. Unrelated backup folders are never traversed.
 */
class AssetFileManager(private val root: File = File("/storage/emulated/0/mir2")) {
    private fun libraryDirectories(): List<File> = listOf(
        File(root, "Data"),
        File(root, "Graphics/Human"),
        File(root, "Graphics/Weapon")
    )

    fun scanLibraries(): List<WilLibrary> {
        if (!root.isDirectory) return emptyList()
        val result = mutableListOf<WilLibrary>()
        for (directory in libraryDirectories()) {
            val files = directory.listFiles() ?: continue
            for (file in files) {
                if (!file.isFile || !file.extension.equals("wil", ignoreCase = true)) continue
                val expectedWixName = file.nameWithoutExtension + ".wix"
                val wix = files.firstOrNull {
                    it.isFile && it.name.equals(expectedWixName, ignoreCase = true)
                } ?: continue
                result += WilLibrary(file.nameWithoutExtension, file, wix)
            }
        }
        return result.distinctBy { it.wil.absolutePath }.sortedWith(
            compareBy<WilLibrary> { it.name.lowercase(Locale.ROOT) }
                .thenBy { it.wil.absolutePath.lowercase(Locale.ROOT) }
        )
    }

    fun findIniFiles(): List<File> {
        if (!root.isDirectory) return emptyList()
        return root.walkTopDown().filter { it.isFile && it.extension.equals("ini", ignoreCase = true) }.toList()
    }
}
