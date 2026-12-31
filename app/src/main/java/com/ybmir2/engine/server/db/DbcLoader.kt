package com.ybmir2.engine.server.db

import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset

/**
 * Minimal dBASE DBF reader for the Monster.DB table.
 * It discovers NAME and APPR columns from the DBF field descriptors;
 * it never fabricates fallback entities.
 */
class DbcLoader {
    var monsterList: List<DbcMonsterEntry> = emptyList()
        private set
    var lastError: String? = null
        private set

    fun load(dataRoot: String): Boolean {
        monsterList = emptyList()
        lastError = null
        val file = File(dataRoot, "Monster.DB")
        if (!file.isFile) {
            lastError = "Monster.DB not found: ${file.absolutePath}"
            return false
        }
        return try {
            val header = RandomAccessFile(file, "r").use { raf ->
                val prefix = ByteArray(0x22)
                raf.readFully(prefix)
                parseParadoxTableHeader(prefix, raf.length())
            }
            if (header != null) {
                lastError = "Paradox DB detected: ${header.recordCount} records, ${header.fieldCount} fields, " +
                    "${header.recordSize} bytes/record, ${header.blockSizeKb} KiB blocks. " +
                    "NAME/APPR field directory is not yet validated; refusing to guess columns."
                return false
            }
            monsterList = readDbf(file)
            true
        } catch (e: Exception) {
            lastError = e.message ?: e.javaClass.simpleName
            false
        }
    }

    private data class Field(val name: String, val type: Char, val length: Int)

    private fun readDbf(file: File): List<DbcMonsterEntry> =
        RandomAccessFile(file, "r").use { raf ->
            require(raf.length() >= 33L) { "DBF header truncated" }
            raf.seek(0)
            val version = raf.readUnsignedByte()
            require(version in setOf(0x02, 0x03, 0x30, 0x31, 0x32, 0x43, 0x83, 0x8B, 0xF5)) {
                "Unsupported Monster.DB format/version: 0x${version.toString(16)}"
            }
            raf.skipBytes(3)
            val recordCount = readU32(raf)
            val headerLength = readU16(raf)
            val recordLength = readU16(raf)
            require(headerLength >= 33 && recordLength >= 1) { "Invalid DBF dimensions" }
            require(headerLength.toLong() <= raf.length()) { "DBF field header exceeds file" }

            val fields = mutableListOf<Field>()
            raf.seek(32)
            while (raf.filePointer < headerLength - 1) {
                val first = raf.readUnsignedByte()
                if (first == 0x0D) break
                val nameBytes = ByteArray(11)
                nameBytes[0] = first.toByte()
                raf.readFully(nameBytes, 1, 10)
                val name = nameBytes.toString(Charsets.US_ASCII).substringBefore('\u0000').trim().uppercase()
                val type = raf.readUnsignedByte().toChar()
                raf.skipBytes(4)
                val length = raf.readUnsignedByte()
                raf.skipBytes(15)
                fields += Field(name, type, length)
            }
            val nameField = fields.firstOrNull { it.name in setOf("NAME", "SNAME", "MONNAME") }
                ?: error("Monster.DB has no recognized name column")
            val apprField = fields.firstOrNull { it.name == "APPR" }
                ?: error("Monster.DB has no APPR column")
            require(fields.sumOf { it.length } + 1 <= recordLength) { "DBF field widths exceed record length" }
            val nameOffset = 1 + fields.takeWhile { it !== nameField }.sumOf { it.length }
            val apprOffset = 1 + fields.takeWhile { it !== apprField }.sumOf { it.length }
            val result = ArrayList<DbcMonsterEntry>(recordCount.coerceAtMost(100_000))
            val charset = runCatching { Charset.forName("GBK") }.getOrDefault(Charsets.UTF_8)
            raf.seek(headerLength.toLong())
            repeat(recordCount.coerceAtMost(1_000_000)) {
                if (raf.filePointer + recordLength > raf.length()) error("DBF record data truncated")
                val record = ByteArray(recordLength)
                raf.readFully(record)
                if (record[0].toInt().toChar() == '*') return@repeat
                val name = String(record, nameOffset, nameField.length, charset).trim('\u0000', ' ')
                val apprText = String(record, apprOffset, apprField.length, Charsets.US_ASCII).trim()
                val appr = apprText.toIntOrNull() ?: return@repeat
                if (name.isNotEmpty() && appr >= 0) result += DbcMonsterEntry(name, appr)
            }
            result
        }

    private fun readU16(raf: RandomAccessFile): Int =
        raf.readUnsignedByte() or (raf.readUnsignedByte() shl 8)

    private fun readU32(raf: RandomAccessFile): Int =
        readU16(raf) or (readU16(raf) shl 16)
}


/** Header facts used only to identify Paradox tables; this is not a record decoder. */
internal data class ParadoxTableHeader(
    val recordSize: Int,
    val headerSize: Int,
    val tableType: Int,
    val blockSizeKb: Int,
    val recordCount: Long,
    val fieldCount: Int
)

internal fun parseParadoxTableHeader(bytes: ByteArray, fileLength: Long): ParadoxTableHeader? {
    if (bytes.size < 0x22) return null
    fun u16(offset: Int) = (bytes[offset].toInt() and 0xff) or
        ((bytes[offset + 1].toInt() and 0xff) shl 8)
    fun u32(offset: Int): Long = u16(offset).toLong() or (u16(offset + 2).toLong() shl 16)
    val recordSize = u16(0)
    val headerSize = u16(2)
    val tableType = bytes[4].toInt() and 0xff
    val blockSizeKb = bytes[5].toInt() and 0xff
    val recordCount = u32(6)
    val fieldCount = bytes[0x21].toInt() and 0xff
    if (recordSize <= 0 || headerSize < 1024 || headerSize % 1024 != 0 ||
        headerSize.toLong() > fileLength || tableType !in setOf(0, 2) ||
        blockSizeKb !in 1..32 || recordCount > 1_000_000L ||
        fieldCount !in 1..255) return null
    return ParadoxTableHeader(recordSize, headerSize, tableType, blockSizeKb, recordCount, fieldCount)
}
