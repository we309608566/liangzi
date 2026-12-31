package com.ybmir2.preview.playback

import com.ybmir2.preview.engine.scheduler.PreviewAction
import java.util.Collections

/**
 * Strict, dependency-free importer for action_lookup.json.
 *
 * Importing a row does not make its evidence verified: the explicit verified
 * flag is retained, and MirActionResolver still blocks false/unverified rows.
 */
object MirActionJsonCodec {
    private const val MAX_DOCUMENT_CHARS = 4 * 1024 * 1024
    private const val MAX_ENTRIES = 100_000
    private const val MAX_FRAMES_PER_ENTRY = 4_096
    private const val MAX_NESTING_DEPTH = 64
    private val sha256Pattern = Regex("^[a-fA-F0-9]{64}$")

    data class ImportedTable(val entries: List<Pair<MirActionLookupKey, MirActionTableEntry>>) {
        val table: MirActionTable = MapMirActionTable(entries.toMap())
        val entryCount: Int get() = entries.size
    }

    fun parse(json: String): ImportedTable {
        require(json.length <= MAX_DOCUMENT_CHARS) { "动作表 JSON 超过 4 MiB 限制" }
        val root = JsonReader(json).readDocument().asObject("根节点")
        root.requireOnly(setOf("schemaVersion", "entries"), "根节点")
        require(root.required("schemaVersion").asInt("schemaVersion") == 1) {
            "不支持的动作表 schemaVersion；当前只接受 1"
        }
        val rows = root.required("entries").asArray("entries")
        require(rows.size <= MAX_ENTRIES) { "动作表条目超过 $MAX_ENTRIES 条" }

        val seen = HashSet<MirActionLookupKey>()
        val entries = rows.mapIndexed { index, value ->
            val where = "entries[$index]"
            val row = value.asObject(where)
            row.requireOnly(
                setOf("appr", "actionType", "direction", "wilName", "frameIndices",
                    "tickMs", "loop", "blendMode", "layer", "hotspotOffsetX",
                    "hotspotOffsetY", "evidence"),
                where
            )
            val actionName = row.required("actionType").asString("$where.actionType")
            val action = runCatching { PreviewAction.valueOf(actionName) }
                .getOrElse { throw IllegalArgumentException("$where.actionType 不支持：$actionName") }
            val key = MirActionLookupKey(
                row.required("appr").asInt("$where.appr"),
                action,
                row.required("direction").asInt("$where.direction")
            )
            require(key.appr >= 0 && key.direction >= 0) { "$where.appr/direction 不可为负数" }
            require(seen.add(key)) { "动作表存在重复键：$key" }

            val wilName = row.required("wilName").asString("$where.wilName")
            require(wilName.isNotBlank() && !wilName.contains('/') && !wilName.contains('\\') &&
                wilName.endsWith(".wil", ignoreCase = true)) {
                "$where.wilName 必须是单个 .wil 文件名，不能包含目录"
            }
            val frames = row.required("frameIndices").asArray("$where.frameIndices")
            require(frames.isNotEmpty() && frames.size <= MAX_FRAMES_PER_ENTRY) {
                "$where.frameIndices 数量必须在 1..$MAX_FRAMES_PER_ENTRY"
            }
            val frameIndices = frames.mapIndexed { frame, item ->
                val n = item.asInt("$where.frameIndices[$frame]")
                require(n >= 0) { "$where.frameIndices[$frame] 不可为负数" }
                n
            }
            val tickMs = row.required("tickMs").asInt("$where.tickMs")
            require(tickMs > 0) { "$where.tickMs 必须大于 0" }
            val blendMode = row.required("blendMode").asInt("$where.blendMode")
            require(blendMode in 0..1) { "$where.blendMode 只接受 0/1" }
            val evidenceObject = row.required("evidence").asObject("$where.evidence")
            evidenceObject.requireOnly(setOf("sourcePath", "sha256", "locator", "verified"), "$where.evidence")
            val sourcePath = evidenceObject.required("sourcePath").asString("$where.evidence.sourcePath")
            val sha256 = evidenceObject.required("sha256").asString("$where.evidence.sha256")
            val locator = evidenceObject.required("locator").asString("$where.evidence.locator")
            val verified = evidenceObject.required("verified").asBoolean("$where.evidence.verified")
            require(sourcePath.isNotBlank() && locator.isNotBlank() && sha256Pattern.matches(sha256)) {
                "$where.evidence 必须包含来源路径、64 位 SHA-256 和定位信息"
            }

            key to MirActionTableEntry(
                wilName = wilName,
                frameIndices = Collections.unmodifiableList(frameIndices),
                tickMs = tickMs,
                loop = row.required("loop").asBoolean("$where.loop"),
                blendMode = blendMode,
                layer = row.required("layer").asInt("$where.layer"),
                hotspotOffsetX = row.required("hotspotOffsetX").asInt("$where.hotspotOffsetX"),
                hotspotOffsetY = row.required("hotspotOffsetY").asInt("$where.hotspotOffsetY"),
                evidence = ActionTableEvidence(sourcePath, sha256, locator, verified)
            )
        }
        return ImportedTable(Collections.unmodifiableList(entries))
    }

    private data class JsonObject(val values: Map<String, JsonValue>) {
        fun required(name: String): JsonValue =
            values[name] ?: throw IllegalArgumentException("缺少必填字段：$name")
        fun requireOnly(allowed: Set<String>, where: String) {
            val unknown = values.keys - allowed
            require(unknown.isEmpty()) { "$where 存在未知字段：${unknown.sorted().joinToString()}" }
        }
    }

    private sealed interface JsonValue {
        data class Obj(val value: JsonObject) : JsonValue
        data class Arr(val value: List<JsonValue>) : JsonValue
        data class Str(val value: String) : JsonValue
        data class Num(val value: String) : JsonValue
        data class Bool(val value: Boolean) : JsonValue
        data object Null : JsonValue
    }

    private fun JsonValue.asObject(where: String) =
        (this as? JsonValue.Obj)?.value ?: throw IllegalArgumentException("$where 必须是对象")
    private fun JsonValue.asArray(where: String) =
        (this as? JsonValue.Arr)?.value ?: throw IllegalArgumentException("$where 必须是数组")
    private fun JsonValue.asString(where: String) =
        (this as? JsonValue.Str)?.value ?: throw IllegalArgumentException("$where 必须是字符串")
    private fun JsonValue.asBoolean(where: String) =
        (this as? JsonValue.Bool)?.value ?: throw IllegalArgumentException("$where 必须是布尔值")
    private fun JsonValue.asInt(where: String): Int {
        val number = (this as? JsonValue.Num)?.value
            ?: throw IllegalArgumentException("$where 必须是整数")
        require(number.matches(Regex("-?(0|[1-9][0-9]*)"))) { "$where 必须是整数" }
        return number.toLongOrNull()?.takeIf { it >= Int.MIN_VALUE.toLong() && it <= Int.MAX_VALUE.toLong() }?.toInt()
            ?: throw IllegalArgumentException("$where 超出整数范围")
    }

    private class JsonReader(private val source: String) {
        private var cursor = 0

        fun readDocument(): JsonValue {
            skipWhitespace()
            val value = readValue()
            skipWhitespace()
            require(cursor == source.length) { "JSON 尾部存在多余内容（位置 $cursor）" }
            return value
        }

        private fun readValue(depth: Int = 0): JsonValue {
            require(depth <= MAX_NESTING_DEPTH) { "JSON 嵌套层级超过 $MAX_NESTING_DEPTH" }
            skipWhitespace()
            require(cursor < source.length) { "JSON 意外结束" }
            return when (source[cursor]) {
                '{' -> readObject(depth + 1)
                '[' -> readArray(depth + 1)
                '"' -> JsonValue.Str(readString())
                't' -> { expectLiteral("true"); JsonValue.Bool(true) }
                'f' -> { expectLiteral("false"); JsonValue.Bool(false) }
                'n' -> { expectLiteral("null"); JsonValue.Null }
                '-', in '0'..'9' -> JsonValue.Num(readNumber())
                else -> throw IllegalArgumentException("JSON 值非法（位置 $cursor）")
            }
        }

        private fun readObject(depth: Int): JsonValue.Obj {
            cursor++
            skipWhitespace()
            val map = LinkedHashMap<String, JsonValue>()
            if (consume('}')) return JsonValue.Obj(JsonObject(map))
            while (true) {
                skipWhitespace()
                require(cursor < source.length && source[cursor] == '"') { "对象键必须是字符串（位置 $cursor）" }
                val key = readString()
                require(!map.containsKey(key)) { "JSON 对象存在重复字段：$key" }
                skipWhitespace()
                expect(':')
                map[key] = readValue(depth)
                skipWhitespace()
                if (consume('}')) break
                expect(',')
            }
            return JsonValue.Obj(JsonObject(map))
        }

        private fun readArray(depth: Int): JsonValue.Arr {
            cursor++
            skipWhitespace()
            val values = ArrayList<JsonValue>()
            if (consume(']')) return JsonValue.Arr(values)
            while (true) {
                values += readValue(depth)
                skipWhitespace()
                if (consume(']')) break
                expect(',')
            }
            return JsonValue.Arr(values)
        }

        private fun readString(): String {
            expect('"')
            val out = StringBuilder()
            while (cursor < source.length) {
                val ch = source[cursor++]
                when {
                    ch == '"' -> return out.toString()
                    ch == '\\' -> {
                        require(cursor < source.length) { "字符串转义不完整" }
                        when (val escaped = source[cursor++]) {
                            '"', '\\', '/' -> out.append(escaped)
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000c')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> {
                                require(cursor + 4 <= source.length) { "Unicode 转义不完整" }
                                val code = source.substring(cursor, cursor + 4).toIntOrNull(16)
                                    ?: throw IllegalArgumentException("Unicode 转义非法")
                                out.append(code.toChar())
                                cursor += 4
                            }
                            else -> throw IllegalArgumentException("字符串转义非法：$escaped")
                        }
                    }
                    ch.code < 0x20 -> throw IllegalArgumentException("字符串包含未转义控制字符")
                    else -> out.append(ch)
                }
            }
            throw IllegalArgumentException("字符串未闭合")
        }

        private fun readNumber(): String {
            val start = cursor
            if (consume('-')) require(cursor < source.length) { "数字不完整" }
            if (consume('0')) {
                require(cursor >= source.length || source[cursor] !in '0'..'9') { "数字前导零非法" }
            } else {
                require(cursor < source.length && source[cursor] in '1'..'9') { "数字格式非法" }
                while (cursor < source.length && source[cursor] in '0'..'9') cursor++
            }
            if (consume('.')) {
                require(cursor < source.length && source[cursor] in '0'..'9') { "小数格式非法" }
                while (cursor < source.length && source[cursor] in '0'..'9') cursor++
            }
            if (cursor < source.length && source[cursor] in "eE") {
                cursor++
                if (cursor < source.length && source[cursor] in "+-") cursor++
                require(cursor < source.length && source[cursor] in '0'..'9') { "指数格式非法" }
                while (cursor < source.length && source[cursor] in '0'..'9') cursor++
            }
            return source.substring(start, cursor)
        }

        private fun expectLiteral(value: String) {
            require(source.startsWith(value, cursor)) { "JSON 字面量非法（位置 $cursor）" }
            cursor += value.length
        }
        private fun expect(ch: Char) {
            require(consume(ch)) { "预期 '$ch'（位置 $cursor）" }
        }
        private fun consume(ch: Char): Boolean {
            if (cursor < source.length && source[cursor] == ch) { cursor++; return true }
            return false
        }
        private fun skipWhitespace() {
            while (cursor < source.length && source[cursor] in charArrayOf(' ', '\n', '\r', '\t')) cursor++
        }
    }
}

/** Immutable lookup table built from one validated JSON import. */
class MapMirActionTable(entries: Map<MirActionLookupKey, MirActionTableEntry>) : MirActionTable {
    private val rows = entries.toMap()
    override fun find(key: MirActionLookupKey): MirActionTableEntry? = rows[key]
}
