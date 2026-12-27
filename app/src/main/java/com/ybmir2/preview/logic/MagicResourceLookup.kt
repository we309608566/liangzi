package com.ybmir2.preview.logic

import java.io.File
import java.util.logging.Logger

/**
 * Magic definitions are accepted only from a verified parser or explicit test registration.
 * The current source tree has no Magic.ini sample and no verified field mapping.
 */
object MagicResourceLookup {
    /** Only true after format is checked against original Delphi source and a real Magic.ini sample. */
    const val INI_VALIDATED: Boolean = false
    private const val TAG = "MagicResourceLookup"
    private val logger = Logger.getLogger(TAG)
    private val definitions = linkedMapOf<Int, MagicDef>()

    /**
     * One-argument entry point deliberately refuses to guess the INI grammar.
     * Once a real ten-year client Magic.ini is available, bind its verified
     * line/section parser here rather than assuming comma-separated columns.
     */
    @Synchronized
    fun loadFromIni(iniFilePath: String) {
        val file = File(iniFilePath)
        require(file.isFile) { "Magic.ini 不存在或不是文件：$iniFilePath" }
        throw UnsupportedOperationException(
            "Magic.ini 格式尚未核验，拒绝猜测字段顺序；请提供原版样本后实现解析器：$iniFilePath"
        )
    }

    /**
     * Parser-injection overload. The caller must supply a parser verified against
     * the actual original Magic.ini format. Returning null skips comments/headers.
     * The registry is replaced only after the entire file parses successfully.
     */
    @Synchronized
    fun loadFromIni(
        iniFilePath: String,
        parseVerifiedLine: (String) -> MagicDef?
    ) {
        val file = File(iniFilePath)
        require(file.isFile) { "Magic.ini 不存在或不是文件：$iniFilePath" }

        val parsed = linkedMapOf<Int, MagicDef>()
        file.bufferedReader().useLines { lines ->
            lines.forEachIndexed { index, line ->
                val raw = line.trim()
                if (raw.isEmpty() || raw.startsWith(";") || raw.startsWith("#")) return@forEachIndexed
                val def = try {
                    parseVerifiedLine(raw)
                } catch (error: Exception) {
                    throw IllegalArgumentException(
                        "Magic.ini 第 ${index + 1} 行解析失败：${error.message}", error
                    )
                } ?: return@forEachIndexed
                require(parsed.put(def.magicId, def) == null) {
                    "Magic.ini 第 ${index + 1} 行出现重复 magicId：${def.magicId}"
                }
            }
        }
        definitions.clear()
        definitions.putAll(parsed)
        if (!INI_VALIDATED) logger.warning(
            "Magic.ini loaded, format not validated against original client source. " +
                "Frame timing / wil mapping may be wrong."
        )
    }

    /**
     * Atomically replace the registry with only server rows whose effect pair
     * has a verified fixed-position client mapping. Duplicate server MagIDs
     * are rejected rather than silently overwriting a physical DB row.
     */
    @Synchronized
    fun replaceFromServerRecords(records: List<ServerMagicRecord>): Int {
        val resolved = records.mapNotNull { record ->
            MagicAnimationCatalog.toPreviewDef(record)
        }
        val duplicateIds = resolved.groupingBy { it.magicId }.eachCount()
            .filterValues { it > 1 }.keys
        require(duplicateIds.isEmpty()) {
            "多个可预览记录共用 MagID，拒绝覆盖：${duplicateIds.sorted()}"
        }
        val replacement = linkedMapOf<Int, MagicDef>()
        resolved.forEach { replacement[it.magicId] = it }
        definitions.clear()
        definitions.putAll(replacement)
        return replacement.size
    }

    /** 调试/临时校验专用；待原版INI真实数据替换，禁止批量虚构配置。 */
    @Synchronized
    fun registerTestDef(def: MagicDef) {
        require(!definitions.containsKey(def.magicId)) {
            "Duplicate MagicId: ${def.magicId}"
        }
        definitions[def.magicId] = def
    }

    @Synchronized
    fun getMagicDef(magicId: Int): MagicDef =
        definitions[magicId]
            ?: throw NoSuchElementException("MagicResourceLookup：不存在 magicId = $magicId")

    @Synchronized
    fun listAll(): List<MagicDef> = definitions.values.toList()

    @Synchronized
    fun clear() {
        definitions.clear()
    }
}
