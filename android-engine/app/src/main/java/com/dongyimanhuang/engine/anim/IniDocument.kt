package com.dongyimanhuang.engine.anim

import java.io.File
import java.nio.charset.Charset
import java.util.Locale

/**
 * Small INI reader for the original client data files.
 *
 * The source files are read as GBK by default. Keys and section names are
 * retained verbatim (lookups are case-insensitive); the reader deliberately
 * does not invent game-specific field names or frame-layout assumptions.
 */
data class IniSection(
    val name: String,
    val values: Map<String, String>
) {
    fun value(key: String): String? = values[key.lowercase(Locale.ROOT)]?.trim()
}

data class IniDocument(val sections: List<IniSection>) {
    fun findSection(name: String): IniSection? =
        sections.firstOrNull { it.name.equals(name, ignoreCase = true) }

    companion object {
        fun read(file: File, charset: Charset = Charset.forName("GBK")): IniDocument =
            parse(file.readText(charset))

        fun parse(text: String): IniDocument {
            data class MutableSection(
                val name: String,
                val values: LinkedHashMap<String, String> = linkedMapOf()
            )

            val sections = mutableListOf<MutableSection>()
            var current = MutableSection("")
            sections += current

            text.lineSequence().forEachIndexed { index, raw ->
                val line = raw.trim().removePrefix("\uFEFF").trim()
                if (line.isEmpty() || line.startsWith(";") || line.startsWith("#")) return@forEachIndexed
                if (line.startsWith("[") && line.contains("]")) {
                    val name = line.substring(1, line.indexOf(']')).trim()
                    current = MutableSection(name)
                    sections += current
                    return@forEachIndexed
                }

                val split = line.indexOf('=')
                if (split <= 0) return@forEachIndexed
                val key = line.substring(0, split).trim()
                var value = line.substring(split + 1).trim()
                // Inline comments are only stripped when separated by whitespace.
                val commentAt = sequenceOf(value.indexOf(" ;"), value.indexOf(" #"))
                    .filter { it >= 0 }.minOrNull()
                if (commentAt != null) value = value.substring(0, commentAt).trim()
                if (key.isNotEmpty()) current.values[key.lowercase(Locale.ROOT)] = value
            }

            return IniDocument(sections
                .filter { it.name.isNotEmpty() || it.values.isNotEmpty() }
                .map { IniSection(it.name, it.values.toMap()) })
        }
    }
}

/** Explicit field-name mapping: callers must supply names verified from the target INI. */
data class IniFieldMap(
    val id: String,
    val name: String,
    val library: String,
    val startIndex: String,
    val frameCount: String,
    val loop: String,
    val frameDelays: String? = null
) {
    fun readMagic(section: IniSection): AnimGroup? {
        val idValue = section.value(id)?.toIntOrNull() ?: return null
        val title = section.value(name)?.takeIf { it.isNotBlank() } ?: "Magic#$idValue"
        val lib = section.value(library)?.takeIf { it.isNotBlank() } ?: return null
        val start = section.value(startIndex)?.toIntOrNull() ?: return null
        val count = section.value(frameCount)?.toIntOrNull() ?: return null
        val loopValue = section.value(loop)?.let(::parseBoolean) ?: return null
        val delays = frameDelays?.let { key ->
            section.value(key)?.split(',', '|', '/')
                ?.mapNotNull { it.trim().toIntOrNull() }
                .orEmpty()
        }.orEmpty()
        if (delays.isNotEmpty() && delays.size != count) return null
        return runCatching {
            AnimGroup(lib, "$title [$idValue]", start, count, loopValue, delays)
        }.getOrNull()
    }

    private fun parseBoolean(raw: String): Boolean? = when (raw.trim().lowercase(Locale.ROOT)) {
        "1", "true", "yes", "y", "on" -> true
        "0", "false", "no", "n", "off" -> false
        else -> null
    }
}
