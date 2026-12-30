package com.ybmir2.preview.index

import io.github.spannm.jackcess.DatabaseBuilder
import java.io.File

/**
 * Reads the active Access database used by the reference Mir2 server.
 * The expected file is Data/Database.mdb (Jet MDB), not dBase .DBF files.
 * The source database is opened read-only and is never modified.
 */
class MdbCatalogReader {
    data class Result(
        val magic: List<MagicItem>,
        val monsters: List<MonsterItem>,
        val source: File
    )

    fun load(dataRoot: File): Result = loadFile(File(dataRoot, "Database.mdb"))

    fun loadFile(databaseFile: File): Result {
        require(databaseFile.isFile && databaseFile.canRead()) {
            "未找到可读取的 Access 数据库：${databaseFile.absolutePath}"
        }

        val database = DatabaseBuilder().withFile(databaseFile).withReadOnly(true).open()
        try {
            val magicTable = database.getTable("Magic")
                ?: error("Database.mdb 缺少 Magic 表")
            val monsterTable = database.getTable("Monster")
                ?: error("Database.mdb 缺少 Monster 表")

            val magic = magicTable.mapNotNull { row ->
                val name = row.stringValue("MagName") ?: return@mapNotNull null
                val id = row.intValue("MagID", "MagId") ?: return@mapNotNull null
                val effectType = row.intValue("EffectType") ?: 0
                val effect = row.intValue("Effect") ?: return@mapNotNull null
                MagicItem(id, name, effectType, effect)
            }

            val monsters = monsterTable.mapNotNull { row ->
                val name = row.stringValue("Name", "NAME") ?: return@mapNotNull null
                val appr = row.intValue("Appr") ?: return@mapNotNull null
                MonsterItem(name, appr)
            }
            return Result(magic, monsters, databaseFile)
        } finally {
            database.close()
        }
    }

    private fun Map<String, Any?>.stringValue(vararg names: String): String? {
        for (name in names) {
            val value = entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
            val text = value?.toString()?.trim()
            if (!text.isNullOrEmpty()) return text
        }
        return null
    }

    private fun Map<String, Any?>.intValue(vararg names: String): Int? {
        for (name in names) {
            val value = entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
            val number = when (value) {
                is Number -> value.toInt()
                is String -> value.trim().toIntOrNull()
                else -> null
            }
            if (number != null) return number
        }
        return null
    }
}
