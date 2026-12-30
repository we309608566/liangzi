package com.ybmir2.preview.index

import java.io.File

class AnimIndexLoader {
    companion object {
        @Volatile private var nativeLoaded = false
        @Synchronized private fun ensureNativeLoaded() {
            if (!nativeLoaded) {
                System.loadLibrary("ybmir2native")
                nativeLoaded = true
            }
        }
    }

    private external fun nativeLoadMapping(baseDir: String): Boolean
    private external fun nativeFeedMagic(effectId: Int): String?
    private external fun nativeFeedMonster(apprId: Int): String?

    fun loadMapping(baseDir: String): Boolean {
        ensureNativeLoaded()
        return nativeLoadMapping(baseDir)
    }

    fun feedMagic(effectId: Int): ProtoAnimResult? {
        ensureNativeLoaded()
        return ProtoAnimResult.parseNative(nativeFeedMagic(effectId))
    }

    fun feedMonster(apprId: Int): ProtoAnimResult? {
        ensureNativeLoaded()
        return ProtoAnimResult.parseNative(nativeFeedMonster(apprId))
    }

    fun loadAllGroups(baseDir: File): List<AnimGroup> {
        val config = File(baseDir, "preview_config/anim_group.csv")
        if (!config.isFile) return emptyList()
        return config.readLines(Charsets.UTF_8)
            .drop(1)
            .filter { it.isNotBlank() }
            .mapNotNull(::parseRow)
    }

    internal fun parseRow(line: String): AnimGroup? {
        val c = splitCsv(line)
        if (c.size < 8) return null
        val start = c[3].toIntOrNull() ?: return null
        val count = c[4].toIntOrNull() ?: return null
        if (c[0].isBlank() || c[2].isBlank() || start < 0 || count <= 0) return null
        return AnimGroup(
            name = c[0].trim(),
            type = c[1].trim(),
            wilName = c[2].trim(),
            startRawIndex = start,
            frameCount = count,
            loop = c[5].trim().equals("true", ignoreCase = true),
            blendMode = c[6].trim().lowercase(),
            comment = c.drop(7).joinToString(",").trim()
        )
    }

    private fun splitCsv(line: String): List<String> {
        val result = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && quoted && i + 1 < line.length && line[i + 1] == '"' -> {
                    cell.append('"'); i++
                }
                ch == '"' -> quoted = !quoted
                ch == ',' && !quoted -> {
                    result += cell.toString(); cell.setLength(0)
                }
                else -> cell.append(ch)
            }
            i++
        }
        result += cell.toString()
        return result
    }
}
