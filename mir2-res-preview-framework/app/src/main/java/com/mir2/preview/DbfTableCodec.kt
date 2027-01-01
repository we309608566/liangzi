package com.mir2.preview

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

data class DbfColumn(
    val name: String,
    val type: Char,
    val size: Int,
    val decimals: Int
)

data class DbfTable(
    val languageDriver: Int,
    val columns: List<DbfColumn>,
    val rows: List<Map<String, String?>>
)

/**
 * Decodes the DBF1 transport emitted by libdbf JNI.
 * Raw field bytes cross JNI as base64 so modified-UTF-8 cannot corrupt legacy text.
 * Only known dBASE language-driver IDs are decoded; unknown code pages fail closed.
 */
object DbfTableCodec {
    fun parse(payload: String): DbfTable {
        if (payload.startsWith("DBFERR\t")) {
            val message = String(DbfBase64.decode(payload.substringAfter('\t')), StandardCharsets.UTF_8)
            throw IllegalArgumentException(message)
        }
        val lines = payload.trimEnd('\n', '\r').split('\n')
        require(lines.isNotEmpty()) { "Empty DBF table payload" }
        val header = splitTabs(lines[0])
        require(header.size == 4 && header[0] == "DBF1") { "Invalid DBF1 header" }
        val languageDriver = header[1].toIntOrNull() ?: error("Invalid DBF language-driver ID")
        val columnCount = header[2].toIntOrNull()?.takeIf { it in 1..256 }
            ?: error("Invalid DBF column count")
        val rowCount = header[3].toIntOrNull()?.takeIf { it in 0..100000 }
            ?: error("Invalid DBF row count")
        require(lines.size >= 1 + columnCount + rowCount) {
            "Truncated DBF1 payload: expected $rowCount rows"
        }

        val charset = charsetFor(languageDriver)
        val columns = (0 until columnCount).map { index ->
            val parts = splitTabs(lines[index + 1])
            require(parts.size == 4) { "Invalid DBF column descriptor $index" }
            val name = decode(DbfBase64.decode(parts[0]), StandardCharsets.US_ASCII)
            require(name.isNotBlank()) { "Empty DBF column name at index $index" }
            val type = parts[1].singleOrNull() ?: error("Invalid DBF column type at index $index")
            val size = parts[2].toIntOrNull()?.takeIf { it in 1..65536 }
                ?: error("Invalid DBF field size at index $index")
            val decimals = parts[3].toIntOrNull()?.takeIf { it in 0..size }
                ?: error("Invalid DBF decimal count at index $index")
            DbfColumn(name, type, size, decimals)
        }

        val rows = ArrayList<Map<String, String?>>(rowCount)
        for (rowIndex in 0 until rowCount) {
            val values = splitTabs(lines[1 + columnCount + rowIndex])
            require(values.size == columnCount) { "DBF row $rowIndex has ${values.size} values, expected $columnCount" }
            val row = LinkedHashMap<String, String?>(columnCount)
            columns.forEachIndexed { columnIndex, column ->
                val encoded = values[columnIndex]
                val bytes = if (encoded == "-") ByteArray(0) else DbfBase64.decode(encoded)
                val value = if (bytes.isEmpty()) "" else decode(bytes, charset)
                row[column.name] = value.trim { it == '\u0000' || it.isWhitespace() }.ifEmpty { null }
            }
            rows += row
        }
        return DbfTable(languageDriver, columns, rows)
    }

    private fun splitTabs(line: String): List<String> {
        val parts = ArrayList<String>()
        var start = 0
        while (true) {
            val end = line.indexOf('\t', start)
            if (end < 0) {
                parts += line.substring(start)
                return parts
            }
            parts += line.substring(start, end)
            start = end + 1
        }
    }

    private fun decode(bytes: ByteArray, charset: Charset): String {
        val decoder = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (error: CharacterCodingException) {
            throw IllegalArgumentException("DBF field bytes are invalid for ${charset.name()}", error)
        }
    }

    private fun charsetFor(languageDriver: Int): Charset = when (languageDriver) {
        0x03 -> Charset.forName("IBM437")
        0x64 -> Charset.forName("IBM852")
        0x65 -> Charset.forName("IBM866")
        0x66 -> Charset.forName("IBM865")
        0x67 -> Charset.forName("IBM861")
        0x68 -> Charset.forName("IBM862")
        0x69 -> Charset.forName("IBM864")
        0x6A -> Charset.forName("IBM737")
        0x6B -> Charset.forName("IBM857")
        0x6C -> Charset.forName("x-IBM874")
        0x6D -> Charset.forName("windows-1255")
        0x6E -> Charset.forName("windows-1256")
        0x6F, 0x74 -> Charset.forName("windows-1257")
        0x70 -> Charset.forName("windows-1251")
        0x71 -> Charset.forName("windows-1250")
        0x72 -> Charset.forName("windows-1254")
        0x73 -> Charset.forName("windows-1253")
        0x57 -> Charset.forName("windows-1252")
        0x7A -> Charset.forName("MS949")
        0x7B -> Charset.forName("GBK")
        0x7C -> Charset.forName("Big5")
        0x7D -> Charset.forName("Shift_JIS")
        0x00 -> StandardCharsets.US_ASCII
        else -> throw IllegalArgumentException("Unsupported DBF language-driver ID: 0x${languageDriver.toString(16)}")
    }
}

/** Small API-24-safe Base64 decoder for the ASCII-only JNI transport. */
internal object DbfBase64 {
    private val decodeTable = IntArray(128) { -1 }.also { table ->
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        alphabet.forEachIndexed { index, char -> table[char.code] = index }
    }

    fun decode(encoded: String): ByteArray {
        val output = ByteArray((encoded.length * 3) / 4 + 3)
        var outputIndex = 0
        var accumulator = 0
        var bitCount = 0
        for (char in encoded) {
            if (char == '=') break
            if (char.isWhitespace()) continue
            val value = if (char.code < decodeTable.size) decodeTable[char.code] else -1
            require(value >= 0) { "Invalid Base64 character in DBF transport" }
            accumulator = ((accumulator shl 6) or value) and 0x00ffffff
            bitCount += 6
            if (bitCount >= 8) {
                bitCount -= 8
                output[outputIndex++] = ((accumulator shr bitCount) and 0xff).toByte()
            }
        }
        return output.copyOf(outputIndex)
    }
}
