package com.ybmir2.preview.logic

import java.io.File
import java.util.Locale

data class WilLibrary(val name: String, val wil: File, val wix: File)

class AssetFileManager(private val root: File = File("/storage/emulated/0/mir2")) {
    fun scanLibraries(): List<WilLibrary> {
        if (!root.isDirectory) return emptyList()
        val result = mutableListOf<WilLibrary>()
        root.walkTopDown().onEnter { it.listFiles() != null }.forEach { file ->
            if (!file.isFile || !file.extension.equals("wil", ignoreCase = true)) return@forEach
            val wix = file.parentFile?.listFiles()?.firstOrNull {
                it.isFile && it.name.equals(file.nameWithoutExtension + ".wix", ignoreCase = true)
            } ?: return@forEach
            result += WilLibrary(file.nameWithoutExtension, file, wix)
        }
        return result.sortedWith(compareBy<WilLibrary> { it.name.lowercase(Locale.ROOT) }
            .thenBy { it.wil.absolutePath.lowercase(Locale.ROOT) })
    }

    fun findIniFiles(): List<File> {
        if (!root.isDirectory) return emptyList()
        return root.walkTopDown().filter { it.isFile && it.extension.equals("ini", ignoreCase = true) }.toList()
    }
}
