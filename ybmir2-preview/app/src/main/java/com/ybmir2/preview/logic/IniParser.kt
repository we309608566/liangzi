package com.ybmir2.preview.logic

import java.io.File
import java.nio.charset.Charset

data class IniEntry(val section: String, val key: String, val value: String)

object IniParser {
    private val gbk: Charset = Charset.forName("GBK")

    fun parse(file: File): List<IniEntry> {
        if (!file.isFile) return emptyList()
        val result = mutableListOf<IniEntry>()
        var section = ""
        file.inputStream().bufferedReader(gbk).useLines { lines ->
            lines.forEach lineLoop@ { raw ->
                val line = raw.trim().removePrefix("\uFEFF")
                if (line.isEmpty() || line.startsWith(";") || line.startsWith("#")) return@lineLoop
                if (line.startsWith("[") && line.endsWith("]") && line.length > 2) {
                    section = line.substring(1, line.length - 1).trim()
                    return@lineLoop
                }
                val split = line.indexOf('=')
                if (split <= 0) return@lineLoop
                val key = line.substring(0, split).trim()
                val value = line.substring(split + 1).trim()
                if (key.isNotEmpty()) result += IniEntry(section, key, value)
            }
        }
        return result
    }
}
