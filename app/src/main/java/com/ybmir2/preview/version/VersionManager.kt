package com.ybmir2.preview.version

import com.ybmir2.preview.dbc.DbcJniWrapper
import com.ybmir2.preview.dbc.DbcRow
import java.io.File

class VersionManager(
    private val root: File = File("/storage/emulated/0/mir2/server"),
    private val publicClient: File = File("/storage/emulated/0/mir2/client")
) {
    data class VersionInfo(
        val versionDir: File,
        val name: String,
        val monsterDb: File,
        val magicDb: File?
    )

    data class LoadedVersion(
        val info: VersionInfo,
        val monsters: List<DbcRow>,
        val magic: List<DbcRow>,
        val warnings: List<String>,
        val clientRoot: File
    )

    @Volatile var selectedVersion: LoadedVersion? = null
        private set

    fun scanVersionList(): List<VersionInfo> {
        if (!root.isDirectory) return emptyList()
        return root.listFiles().orEmpty()
            .filter { it.isDirectory }
            .mapNotNull { dir ->
                val dbcDir = childIgnoreCase(dir, "DBC") ?: return@mapNotNull null
                val monster = childIgnoreCase(dbcDir, "Monster.DB")
                    ?.takeIf { it.isFile && it.canRead() } ?: return@mapNotNull null
                val magic = childIgnoreCase(dbcDir, "Magic.DB")
                    ?.takeIf { it.isFile && it.canRead() }
                VersionInfo(dir, dir.name, monster, magic)
            }
            .sortedBy { it.name.lowercase() }
    }

    /** Call from an IO/background thread. Both DB and DBT are opened read-only in native code. */
    fun loadVersion(info: VersionInfo): LoadedVersion {
        val monsterResult = DbcJniWrapper.loadMonster(info.monsterDb.absolutePath)
        require(monsterResult.error == null) { monsterResult.error ?: "Monster.DB 读取失败" }
        require(monsterResult.rows.isNotEmpty()) { "Monster.DB 没有可识别的 Appr 记录" }

        val warnings = mutableListOf<String>()
        val magicRows = info.magicDb?.let { file ->
            val result = DbcJniWrapper.loadMagic(file.absolutePath)
            if (result.error != null) warnings += "Magic.DB：${result.error}"
            result.rows
        } ?: run {
            warnings += "未找到 Magic.DB，当前版本仅加载怪物表"
            emptyList()
        }

        val versionPatch = childIgnoreCase(info.versionDir, "client_patch")
            ?.takeIf { it.isDirectory && it.canRead() }
        // Patch files override the shared base client as a whole directory source.
        val clientRoot = versionPatch ?: publicClient
        val loaded = LoadedVersion(info, monsterResult.rows, magicRows, warnings, clientRoot)
        selectedVersion = loaded
        return loaded
    }

    fun getOverrideMappingFile(): File? {
        val versionDir = selectedVersion?.info?.versionDir ?: return null
        return File(versionDir, "override_appearance.json").takeIf { it.isFile && it.canRead() }
    }

    fun clearSelection() { selectedVersion = null }

    private fun childIgnoreCase(parent: File, childName: String): File? {
        return parent.listFiles()?.firstOrNull { it.name.equals(childName, ignoreCase = true) }
    }
}
