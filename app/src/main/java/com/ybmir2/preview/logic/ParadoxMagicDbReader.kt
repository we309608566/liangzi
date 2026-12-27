package com.ybmir2.preview.logic

import java.nio.charset.Charset

/**
 * Reader for the Paradox 7, unindexed Magic.DB table shipped with the
 * reference Mir2 server package.
 *
 * This intentionally supports only the field types present in that verified
 * table (Alpha and Long). It validates the header, field directory and linked
 * data-block chain instead of assuming that records are stored contiguously.
 */
object ParadoxMagicDbReader {
    private const val HEADER_FIXED_SIZE = 0x78
    private const val FIELD_DIRECTORY_OFFSET = 0x78
    private const val PARADOX_7_VERSION = 0x0C
    private const val PARADOX_7_NAME_AREA_EXTRA = 182
    private const val FIELD_TYPE_ALPHA = 0x01
    private const val FIELD_TYPE_LONG = 0x04
    private val MAGIC_DB_CHARSET: Charset = Charset.forName("GBK")

    data class Field(val name: String, val type: Int, val size: Int, val recordOffset: Int)

    data class Record internal constructor(private val values: Map<String, Any>) {
        fun int(name: String): Int =
            values[name] as? Int
                ?: throw IllegalArgumentException("Magic.DB 字段不是 Long 或不存在：$name")

        fun text(name: String): String =
            values[name] as? String
                ?: throw IllegalArgumentException("Magic.DB 字段不是 Alpha 或不存在：$name")

        fun values(): Map<String, Any> = values.toMap()
    }

    data class Table(
        val recordSize: Int,
        val blockSize: Int,
        val fields: List<Field>,
        val records: List<Record>
    ) {
        fun field(name: String): Field? = fields.firstOrNull { it.name == name }

        /** Keeps every physical row, including duplicate MagID values. */
        fun toServerMagicRecords(): List<ServerMagicRecord> = records.map { row ->
            ServerMagicRecord(
                magicId = row.int("MagID"),
                name = row.text("MagName"),
                effectType = row.int("EffectType"),
                effectNumber = row.int("Effect"),
                delayMs = row.int("Delay")
            )
        }
    }

    fun read(bytes: ByteArray): Table {
        require(bytes.size >= HEADER_FIXED_SIZE) { "Magic.DB 文件头不完整" }

        val recordSize = u16(bytes, 0x00)
        val headerSize = u16(bytes, 0x02)
        val fileType = u8(bytes, 0x04)
        val blockSizeKiB = u8(bytes, 0x05)
        val recordCount = u32(bytes, 0x06)
        val fileBlocks = u16(bytes, 0x0C)
        val firstBlock = u16(bytes, 0x0E)
        val lastBlock = u16(bytes, 0x10)
        val fieldCount = u8(bytes, 0x21)
        val version = u8(bytes, 0x39)

        require(version == PARADOX_7_VERSION) {
            "只支持 Paradox 7（版本码 0x0C），实际为 0x${version.toString(16)}"
        }
        require(fileType == 2) { "Magic.DB 应为未索引 Paradox DB（fileType=2）" }
        require(recordSize > 0) { "记录宽度无效" }
        require(headerSize >= HEADER_FIXED_SIZE && headerSize % 1024 == 0) {
            "Paradox headerSize 无效：$headerSize"
        }
        require(blockSizeKiB in 1..32) { "Paradox 数据块大小无效：$blockSizeKiB KiB" }
        require(recordCount <= Int.MAX_VALUE.toLong()) { "记录数超过可处理范围" }
        require(fieldCount > 0) { "字段数为零" }
        require(fileBlocks > 0 && firstBlock in 1..fileBlocks && lastBlock in 1..fileBlocks) {
            "数据块链头尾编号无效"
        }

        val blockSize = blockSizeKiB * 1024
        val minimumFileSize = headerSize.toLong() + fileBlocks.toLong() * blockSize
        require(bytes.size.toLong() >= minimumFileSize) {
            "Magic.DB 数据块不完整：需要至少 $minimumFileSize bytes，实际 ${bytes.size}"
        }

        val fields = readFields(bytes, fieldCount, headerSize)
        val calculatedRecordSize = fields.sumOf { it.size }
        require(calculatedRecordSize == recordSize) {
            "字段宽度合计 $calculatedRecordSize 与头部记录宽度 $recordSize 不一致"
        }

        val records = readRecords(
            bytes, headerSize, blockSize, fileBlocks, firstBlock, lastBlock,
            recordCount.toInt(), recordSize, fields
        )
        return Table(recordSize, blockSize, fields, records)
    }

    private fun readFields(bytes: ByteArray, fieldCount: Int, headerSize: Int): List<Field> {
        val descriptorsEnd = FIELD_DIRECTORY_OFFSET + fieldCount * 2
        require(descriptorsEnd <= headerSize) { "字段描述符超出文件头范围" }

        val nameStart = FIELD_DIRECTORY_OFFSET + 83 + 6 * fieldCount +
            PARADOX_7_NAME_AREA_EXTRA
        require(nameStart < headerSize) { "字段名目录超出文件头范围" }

        val fields = ArrayList<Field>(fieldCount)
        val names = HashSet<String>()
        var nameOffset = nameStart
        var recordOffset = 0

        repeat(fieldCount) { index ->
            val descriptorOffset = FIELD_DIRECTORY_OFFSET + index * 2
            val type = u8(bytes, descriptorOffset)
            val size = u8(bytes, descriptorOffset + 1)
            val name = readCString(bytes, nameOffset, headerSize)
            require(name.isNotBlank()) { "第 ${index + 1} 个字段名为空" }
            require(names.add(name)) { "字段名重复：$name" }

            when (type) {
                FIELD_TYPE_ALPHA -> require(size in 1..255) {
                    "Alpha 字段宽度无效：$name ($size)"
                }
                FIELD_TYPE_LONG -> require(size == 4) {
                    "Long 字段必须为 4 字节：$name ($size)"
                }
                else -> throw IllegalArgumentException(
                    "Magic.DB 出现当前读取器未支持的 Paradox 字段类型 " +
                        "0x${type.toString(16)}：$name"
                )
            }

            fields += Field(name, type, size, recordOffset)
            recordOffset += size
            nameOffset += name.length + 1
            require(nameOffset <= headerSize) { "字段名目录超出文件头范围" }
        }
        return fields
    }

    private fun readRecords(
        bytes: ByteArray,
        headerSize: Int,
        blockSize: Int,
        fileBlocks: Int,
        firstBlock: Int,
        lastBlock: Int,
        expectedRecordCount: Int,
        recordSize: Int,
        fields: List<Field>
    ): List<Record> {
        val records = ArrayList<Record>(expectedRecordCount)
        val visited = HashSet<Int>()
        var blockNumber = firstBlock
        var expectedPrevious = 0

        while (blockNumber != 0) {
            require(blockNumber in 1..fileBlocks) { "数据块编号越界：$blockNumber" }
            require(visited.add(blockNumber)) { "数据块链出现循环：$blockNumber" }

            val blockOffset = headerSize + (blockNumber - 1) * blockSize
            val nextBlock = u16(bytes, blockOffset)
            val previousBlock = u16(bytes, blockOffset + 2)
            val lastRecordOffset = i16(bytes, blockOffset + 4)

            require(previousBlock == expectedPrevious) {
                "数据块 $blockNumber 的 prev=$previousBlock，预期 $expectedPrevious"
            }

            val recordsInBlock = if (lastRecordOffset < 0) {
                require(lastRecordOffset == -recordSize) {
                    "数据块 $blockNumber 的空块偏移无效：$lastRecordOffset"
                }
                0
            } else {
                require(lastRecordOffset % recordSize == 0) {
                    "数据块 $blockNumber 的末记录偏移未对齐：$lastRecordOffset"
                }
                lastRecordOffset / recordSize + 1
            }
            require(6L + recordsInBlock.toLong() * recordSize <= blockSize.toLong()) {
                "数据块 $blockNumber 的记录超出块边界"
            }

            repeat(recordsInBlock) { index ->
                val rowOffset = blockOffset + 6 + index * recordSize
                val values = LinkedHashMap<String, Any>(fields.size)
                fields.forEach { field ->
                    val valueOffset = rowOffset + field.recordOffset
                    val value: Any = when (field.type) {
                        FIELD_TYPE_ALPHA -> {
                            val raw = bytes.copyOfRange(valueOffset, valueOffset + field.size)
                            val end = raw.indexOf(0).let { if (it < 0) raw.size else it }
                            String(raw, 0, end, MAGIC_DB_CHARSET).trimEnd()
                        }
                        FIELD_TYPE_LONG -> paradoxLong(bytes, valueOffset)
                        else -> error("validated field type changed")
                    }
                    values[field.name] = value
                }
                records += Record(values)
            }

            expectedPrevious = blockNumber
            blockNumber = nextBlock
            require(visited.size <= fileBlocks) { "数据块链超过声明块数" }
        }

        require(expectedPrevious == lastBlock) {
            "数据块链末尾为 $expectedPrevious，头部声明为 $lastBlock"
        }
        require(visited.size == fileBlocks) {
            "已遍历 ${visited.size} 个数据块，头部声明 $fileBlocks 个"
        }
        require(records.size == expectedRecordCount) {
            "实际解析 ${records.size} 条记录，头部声明 $expectedRecordCount 条"
        }
        return records
    }

    /** Paradox Long: big-endian signed 32-bit value with the high bit of byte 0 inverted. */
    private fun paradoxLong(bytes: ByteArray, offset: Int): Int {
        val b0 = u8(bytes, offset) xor 0x80
        return (b0 shl 24) or
            (u8(bytes, offset + 1) shl 16) or
            (u8(bytes, offset + 2) shl 8) or
            u8(bytes, offset + 3)
    }

    private fun readCString(bytes: ByteArray, offset: Int, limit: Int): String {
        require(offset in 0 until limit && limit <= bytes.size) { "字段名起始位置越界" }
        var end = offset
        while (end < limit && bytes[end].toInt() != 0) end++
        require(end < bytes.size) { "字段名缺少 NUL 结束符" }
        return bytes.copyOfRange(offset, end).toString(Charsets.US_ASCII)
    }

    private fun u8(bytes: ByteArray, offset: Int): Int {
        require(offset >= 0 && offset < bytes.size) { "文件偏移越界：$offset" }
        return bytes[offset].toInt() and 0xFF
    }

    private fun u16(bytes: ByteArray, offset: Int): Int =
        u8(bytes, offset) or (u8(bytes, offset + 1) shl 8)

    private fun i16(bytes: ByteArray, offset: Int): Int {
        val value = u16(bytes, offset)
        return if (value and 0x8000 != 0) value - 0x10000 else value
    }

    private fun u32(bytes: ByteArray, offset: Int): Long =
        u8(bytes, offset).toLong() or
            (u8(bytes, offset + 1).toLong() shl 8) or
            (u8(bytes, offset + 2).toLong() shl 16) or
            (u8(bytes, offset + 3).toLong() shl 24)
}
