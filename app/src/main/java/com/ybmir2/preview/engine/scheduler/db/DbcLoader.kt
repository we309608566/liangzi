package com.ybmir2.preview.engine.scheduler.db

import com.ybmir2.preview.dbc.DbcJniWrapper
import java.io.File

data class PreviewEntity(
    val name: String,
    val appr: Int,
    val isPlayer: Boolean
)

data class DbcLoadResult(
    val entities: List<PreviewEntity>,
    val error: String?
)

/**
 * Reads the actual server-side Monster.DB through the existing native
 * Paradox/DBF loader. It never supplies fabricated fallback monsters.
 */
class DbcLoader {
    fun loadMonsterDb(serverVersionRoot: File): DbcLoadResult {
        val dbFile = File(serverVersionRoot, "DBC/Monster.DB")
        if (!dbFile.isFile) {
            return DbcLoadResult(emptyList(), "未找到服务端数据库：${dbFile.absolutePath}")
        }

        val parsed = runCatching { DbcJniWrapper.loadMonster(dbFile.absolutePath) }
            .getOrElse {
                return DbcLoadResult(emptyList(), "Monster.DB 读取失败：${it.message}")
            }
        if (parsed.error != null) {
            return DbcLoadResult(emptyList(), "Monster.DB 解析失败：${parsed.error}")
        }

        val monsters = parsed.rows.mapNotNull { row ->
            val appr = row.intField("Appr", "Appearance") ?: return@mapNotNull null
            if (appr < 0 || row.name.isBlank()) return@mapNotNull null
            PreviewEntity(row.name, appr, false)
        }
        val entities = listOf(PreviewEntity("玩家（人物）", 0, true)) + monsters
        return DbcLoadResult(entities, null)
    }
}
