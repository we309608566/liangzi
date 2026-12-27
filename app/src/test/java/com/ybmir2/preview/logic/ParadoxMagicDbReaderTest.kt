package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.charset.Charset

class ParadoxMagicDbReaderTest {
    @Test
    fun readsLinkedParadoxSevenBlocksAndAllDeclaredFields() {
        val bytes = sampleTable()
        val table = ParadoxMagicDbReader.read(bytes)

        assertEquals(28, table.recordSize)
        assertEquals(1024, table.blockSize)
        assertEquals(5, table.fields.size)
        assertEquals(2, table.records.size)

        val first = table.records[0]
        assertEquals(23, first.int("MagID"))
        assertEquals("爆裂火焰", first.text("MagName"))
        assertEquals(2, first.int("EffectType"))
        assertEquals(21, first.int("Effect"))
        assertEquals(10, first.int("Delay"))

        val second = table.records[1]
        assertEquals(23, second.int("MagID"))
        assertEquals("群体雷电术", second.text("MagName"))
        assertEquals(7, second.int("EffectType"))
        assertEquals(9, second.int("Effect"))
        assertEquals(-9, second.int("Delay"))
    }

    @Test
    fun projectsEveryParsedRowWithoutCollapsingDuplicateSkillIds() {
        val records = ParadoxMagicDbReader.read(sampleTable()).toServerMagicRecords()

        assertEquals(2, records.size)
        assertEquals(23, records[0].magicId)
        assertEquals(21, records[0].effectNumber)
        assertEquals(23, records[1].magicId)
        assertEquals(records[0].magicId, records[1].magicId)
        assertEquals(9, records[1].effectNumber)
        assertEquals(10, records[0].delayMs)
        assertEquals(-9, records[1].delayMs)

        val explosion = MagicAnimationCatalog.resolve(records[0])
        val thunder = MagicAnimationCatalog.resolve(records[1])
        assertNotNull(explosion)
        assertNotNull(thunder)
        assertEquals("Magic", explosion!!.wilAssetKey)
        assertEquals("Magic2", thunder!!.wilAssetKey)
    }

    @Test
    fun rejectsBrokenDataBlockChainInsteadOfReturningPartialRows() {
        val bytes = sampleTable()
        putU16(bytes, 2048, 0)

        assertThrows(IllegalArgumentException::class.java) {
            ParadoxMagicDbReader.read(bytes)
        }
    }

    @Test
    fun rejectsRecordWidthThatDoesNotMatchFieldDirectory() {
        val bytes = sampleTable()
        putU16(bytes, 0, 29)

        assertThrows(IllegalArgumentException::class.java) {
            ParadoxMagicDbReader.read(bytes)
        }
    }

    private fun sampleTable(): ByteArray {
        val fields = listOf(
            Triple("MagID", 0x04, 4),
            Triple("MagName", 0x01, 12),
            Triple("EffectType", 0x04, 4),
            Triple("Effect", 0x04, 4),
            Triple("Delay", 0x04, 4)
        )
        val recordSize = fields.sumOf { it.third }
        val headerSize = 2048
        val blockSize = 1024
        val bytes = ByteArray(headerSize + blockSize * 2)

        putU16(bytes, 0, recordSize)
        putU16(bytes, 2, headerSize)
        bytes[4] = 2
        bytes[5] = 1
        putU32(bytes, 6, 2)
        putU16(bytes, 10, 2)
        putU16(bytes, 12, 2)
        putU16(bytes, 14, 1)
        putU16(bytes, 16, 2)
        bytes[0x21] = fields.size.toByte()
        bytes[0x39] = 0x0C

        fields.forEachIndexed { index, field ->
            bytes[0x78 + index * 2] = field.second.toByte()
            bytes[0x79 + index * 2] = field.third.toByte()
        }
        var nameOffset = 0x78 + 83 + 6 * fields.size + 182
        fields.forEach { field ->
            val name = field.first.toByteArray(Charsets.US_ASCII)
            name.copyInto(bytes, nameOffset)
            nameOffset += name.size + 1
        }

        writeBlock(bytes, headerSize, blockSize, blockNumber = 1, next = 2, previous = 0,
            magId = 23, name = "爆裂火焰", effectType = 2, effect = 21, delay = 10)
        writeBlock(bytes, headerSize, blockSize, blockNumber = 2, next = 0, previous = 1,
            magId = 23, name = "群体雷电术", effectType = 7, effect = 9, delay = -9)
        return bytes
    }

    private fun writeBlock(
        bytes: ByteArray,
        headerSize: Int,
        blockSize: Int,
        blockNumber: Int,
        next: Int,
        previous: Int,
        magId: Int,
        name: String,
        effectType: Int,
        effect: Int,
        delay: Int
    ) {
        val blockOffset = headerSize + (blockNumber - 1) * blockSize
        putU16(bytes, blockOffset, next)
        putU16(bytes, blockOffset + 2, previous)
        putU16(bytes, blockOffset + 4, 0)
        val row = blockOffset + 6
        putParadoxLong(bytes, row, magId)
        val nameBytes = name.toByteArray(Charset.forName("GBK"))
        nameBytes.copyInto(bytes, row + 4)
        putParadoxLong(bytes, row + 16, effectType)
        putParadoxLong(bytes, row + 20, effect)
        putParadoxLong(bytes, row + 24, delay)
    }

    private fun putParadoxLong(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = ((value ushr 24) xor 0x80).toByte()
        bytes[offset + 1] = (value ushr 16).toByte()
        bytes[offset + 2] = (value ushr 8).toByte()
        bytes[offset + 3] = value.toByte()
    }

    private fun putU16(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = value.toByte()
        bytes[offset + 1] = (value ushr 8).toByte()
    }

    private fun putU32(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = value.toByte()
        bytes[offset + 1] = (value ushr 8).toByte()
        bytes[offset + 2] = (value ushr 16).toByte()
        bytes[offset + 3] = (value ushr 24).toByte()
    }
}
