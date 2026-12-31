package com.ybmir2.engine.server.db

import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset

/**
 * Reads the target Paradox Monster.DB table and a conservative DBF fallback.
 * No entities are synthesized: NAME and APPR must be present in the file schema.
 */
class DbcLoader {
    var monsterList: List<DbcMonsterEntry> = emptyList()
        private set
    var lastError: String? = null
        private set
    var loadedFrom: String? = null
        private set

    fun load(dataRoot: String): Boolean {
        monsterList = emptyList()
        lastError = null
        loadedFrom = null
        val root = File(dataRoot)
        val candidates = listOf(
            File(root, "Monster.DB"),
            File(root.parentFile, "mirserver/Mud2/DB/Monster.DB")
        ).distinctBy { it.absolutePath }
        val file = candidates.firstOrNull { it.isFile }
        if (file == null) {
            lastError = "Monster.DB not found. Checked: ${candidates.joinToString { it.absolutePath }}"
            return false
        }
        return try {
            loadedFrom = file.absolutePath
            val bytes = file.readBytes()
            val paradox = parseParadoxTableHeader(bytes, bytes.size.toLong())
            monsterList = if (paradox != null) {
                readParadoxTable(bytes, paradox)
            } else {
                readDbf(file)
            }
            true
        } catch (e: Exception) {
            lastError = e.message ?: e.javaClass.simpleName
            monsterList = emptyList()
            false
        }
    }

    private data class DbfField(val name: String, val length: Int)

    private fun readDbf(file: File): List<DbcMonsterEntry> =
        RandomAccessFile(file, "r").use { raf ->
            require(raf.length() >= 33L) { "Monster.DB is neither a supported Paradox table nor a valid DBF file" }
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

            val fields = mutableListOf<DbfField>()
            raf.seek(32)
            while (raf.filePointer < headerLength - 1) {
                val first = raf.readUnsignedByte()
                if (first == 0x0D) break
                val nameBytes = ByteArray(11)
                nameBytes[0] = first.toByte()
                raf.readFully(nameBytes, 1, 10)
                val name = nameBytes.toString(Charsets.US_ASCII).substringBefore('\u0000').trim().uppercase()
                raf.readUnsignedByte() // DBF field type
                raf.skipBytes(4)
                val length = raf.readUnsignedByte()
                raf.skipBytes(15)
                fields += DbfField(name, length)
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

internal data class ParadoxTableHeader(
    val recordSize: Int,
    val headerSize: Int,
    val tableType: Int,
    val blockSizeKb: Int,
    val recordCount: Long,
    val fieldCount: Int,
    val fileVersion: Int,
    val encrypted: Boolean,
    val fileBlocks: Int,
    val firstBlock: Int
)

/** Paradox .DB header parser. Header values are little-endian. */
internal fun parseParadoxTableHeader(bytes: ByteArray, fileLength: Long): ParadoxTableHeader? {
    if (bytes.size < 0x60) return null
    fun u16(offset: Int) = (bytes[offset].toInt() and 0xff) or
        ((bytes[offset + 1].toInt() and 0xff) shl 8)
    fun u32(offset: Int): Long = u16(offset).toLong() or (u16(offset + 2).toLong() shl 16)

    val recordSize = u16(0)
    val headerSize = u16(2)
    val tableType = bytes[4].toInt() and 0xff
    val blockSizeKb = bytes[5].toInt() and 0xff
    val recordCount = u32(6)
    val fileBlocks = u16(0x0c)
    val firstBlock = u16(0x0e)
    val fieldCount = u16(0x21)
    val fileVersion = bytes[0x39].toInt() and 0xff
    val encryption1 = u32(0x25)
    val encryption2 = u32(0x5c)
    val encrypted = if (fileVersion <= 4 || tableType !in setOf(0, 2, 3, 5)) {
        encryption1 != 0L
    } else {
        encryption2 != 0L
    }
    if (recordSize <= 0 || headerSize < 1024 || headerSize % 1024 != 0 ||
        headerSize.toLong() > fileLength || tableType !in setOf(0, 2) ||
        blockSizeKb !in 1..4 || recordCount > 1_000_000L ||
        fieldCount !in 1..255 || fileBlocks > 4096 ||
        (recordCount > 0 && firstBlock == 0)) return null
    return ParadoxTableHeader(
        recordSize, headerSize, tableType, blockSizeKb, recordCount,
        fieldCount, fileVersion, encrypted, fileBlocks, firstBlock
    )
}

private data class ParadoxField(val name: String, val type: Int, val size: Int, val offset: Int)

internal fun readParadoxTable(bytes: ByteArray, header: ParadoxTableHeader): List<DbcMonsterEntry> {
    require(!header.encrypted) { "Monster.DB is an encrypted Paradox table; a valid table password/key is required" }
    require(header.fileVersion >= 5) { "Paradox table version ${header.fileVersion} is not yet supported" }

    val fieldInfoOffset = if (header.fileVersion <= 4) 0x58 else 0x78
    val tableNameLength = if (header.fileVersion >= 0x0c) 261 else 79
    val descriptorEnd = fieldInfoOffset + header.fieldCount * 2
    require(descriptorEnd <= header.headerSize) { "Paradox field descriptors exceed header" }

    val fields = ArrayList<ParadoxField>(header.fieldCount)
    var recordOffset = 0
    for (index in 0 until header.fieldCount) {
        val type = bytes[fieldInfoOffset + index * 2].toInt() and 0xff
        val declaredSize = bytes[fieldInfoOffset + index * 2 + 1].toInt() and 0xff
        val size = if (type == 0x17) 17 else declaredSize
        require(size > 0) { "Invalid Paradox field width at index $index" }
        fields += ParadoxField("", type, size, recordOffset)
        recordOffset += size
    }
    require(recordOffset == header.recordSize) {
        "Paradox field widths ($recordOffset) do not match record size (${header.recordSize})"
    }

    val namesOffset = descriptorEnd + 4 + header.fieldCount * 4 + tableNameLength
    require(namesOffset < header.headerSize) { "Paradox field-name directory exceeds header" }
    var nameCursor = namesOffset
    val namedFields = fields.mapIndexed { index, field ->
        val end = bytes.indexOfZero(nameCursor, header.headerSize)
        require(end >= nameCursor) { "Paradox field name $index is unterminated" }
        val name = String(bytes, nameCursor, end - nameCursor, Charsets.US_ASCII).trim()
        require(name.isNotEmpty()) { "Paradox field name $index is empty" }
        nameCursor = end + 1
        field.copy(name = name.uppercase())
    }
    val nameField = namedFields.firstOrNull { it.name == "NAME" }
        ?: error("Paradox Monster.DB has no NAME field")
    val apprField = namedFields.firstOrNull { it.name == "APPR" }
        ?: error("Paradox Monster.DB has no APPR field")
    require(nameField.type == 0x01) { "Paradox NAME field is not Alpha" }
    require(apprField.type == 0x04 && apprField.size == 4) { "Paradox APPR field is not a 4-byte Long integer" }

    val blockSize = header.blockSizeKb * 1024
    val result = ArrayList<DbcMonsterEntry>(header.recordCount.toInt())
    val visited = HashSet<Int>()
    val charset = Charset.forName("GBK")
    var blockId = header.firstBlock
    while (blockId != 0) {
        require(visited.add(blockId)) { "Paradox data-block chain contains a cycle at block $blockId" }
        require(visited.size <= header.fileBlocks) { "Paradox data-block chain exceeds declared block count" }
        val blockOffset = header.headerSize.toLong() + (blockId - 1L) * blockSize
        require(blockOffset + 6 <= bytes.size) { "Paradox data block $blockId is outside file" }
        val base = blockOffset.toInt()
        val nextBlock = bytes.readU16(base)
        val storedBlockNumber = bytes.readU16(base + 2)
        val additionalDataSize = bytes.readS16(base + 4)
        require(storedBlockNumber == blockId - 1) { "Paradox block number mismatch at block $blockId" }
        require(additionalDataSize >= 0 && additionalDataSize % header.recordSize == 0) {
            "Invalid Paradox data size in block $blockId"
        }
        val recordsInBlock = additionalDataSize / header.recordSize + 1
        val dataStart = base + 6
        require(dataStart.toLong() + recordsInBlock.toLong() * header.recordSize <=
            minOf(blockOffset + blockSize, bytes.size.toLong())) {
            "Paradox records exceed data block $blockId"
        }

        repeat(recordsInBlock) { rowIndex ->
            val rowStart = dataStart + rowIndex * header.recordSize
            val nameBytes = bytes.copyOfRange(
                rowStart + nameField.offset, rowStart + nameField.offset + nameField.size
            )
            val name = String(nameBytes, charset).trim('\u0000', ' ')
            val appr = bytes.readParadoxLong(rowStart + apprField.offset)
            if (name.isNotEmpty() && appr >= 0) result += DbcMonsterEntry(name, appr)
        }
        blockId = nextBlock
    }
    require(visited.size == header.fileBlocks) {
        "Paradox block chain length ${visited.size} differs from declared ${header.fileBlocks}"
    }
    require(result.size.toLong() == header.recordCount) {
        "Paradox record count mismatch: decoded ${result.size}, header declares ${header.recordCount}"
    }
    return result
}

private fun ByteArray.indexOfZero(start: Int, limit: Int): Int {
    for (index in start until limit) if (this[index].toInt() == 0) return index
    return -1
}

private fun ByteArray.readU16(offset: Int): Int =
    (this[offset].toInt() and 0xff) or ((this[offset + 1].toInt() and 0xff) shl 8)

private fun ByteArray.readS16(offset: Int): Int {
    val value = readU16(offset)
    return if (value and 0x8000 != 0) value - 0x10000 else value
}

/** Paradox numeric values are big-endian with the high bit of the first byte inverted. */
private fun ByteArray.readParadoxLong(offset: Int): Int {
    val first = (this[offset].toInt() and 0xff) xor 0x80
    return (first shl 24) or
        ((this[offset + 1].toInt() and 0xff) shl 16) or
        ((this[offset + 2].toInt() and 0xff) shl 8) or
        (this[offset + 3].toInt() and 0xff)
}
