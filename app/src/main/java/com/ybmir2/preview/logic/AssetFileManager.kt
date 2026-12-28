package com.ybmir2.preview.logic

import java.io.File
import java.util.Locale

class AssetFileManager(val rootPath: String = DEFAULT_ROOT) {
    fun listWilFiles(): List<String> {
        val dir = File(rootPath)
        if (!dir.isDirectory || !dir.canRead()) return emptyList()
        return dir.listFiles()?.asSequence()
            ?.filter { it.isFile && it.extension.lowercase(Locale.ROOT) == "wil" }
            ?.map { it.name }
            ?.sorted()
            ?.toList() ?: emptyList()
    }
    fun getFullWilPath(wilName: String): String {
        require(File(wilName).name == wilName && wilName.lowercase(Locale.ROOT).endsWith(".wil"))
        return File(rootPath, wilName).absolutePath
    }
    companion object { const val DEFAULT_ROOT = "/storage/emulated/0/mir2/data/" }
}
