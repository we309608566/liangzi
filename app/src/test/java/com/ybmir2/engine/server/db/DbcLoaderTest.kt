package com.ybmir2.engine.server.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class DbcLoaderTest {
    @Test fun parsesParadox7NameAndApprFields() {
        val bytes = ByteArray(2048 + 1024)
        fun put16(offset: Int, value: Int) {
            bytes[offset] = value.toByte()
            bytes[offset + 1] = (value ushr 8).toByte()
        }
        fun put32(offset: Int, value: Int) {
            put16(offset, value and 0xffff)
            put16(offset + 2, value ushr 16)
        }
        put16(0, 14) // Name(10) + Appr(LongInt)
        put16(2, 2048)
        bytes[4] = 2
        bytes[5] = 1
        put32(6, 1)
        put16(0x0c, 1)
        put16(0x0e, 1)
        put16(0x10, 1)
        put16(0x21, 2)
        put32(0x25, 0xff00ff00.toInt())
        bytes[0x39] = 12 // Paradox 7
        put32(0x5c, 0)
        bytes[0x78] = 1; bytes[0x79] = 10
        bytes[0x7a] = 4; bytes[0x7b] = 4
        val namesOffset = 0x78 + 2 * 2 + 4 + 4 * 2 + 261
        val fieldNames = "Name\u0000Appr\u0000".toByteArray(Charsets.US_ASCII)
        fieldNames.copyInto(bytes, namesOffset)

        val block = 2048
        put16(block, 0) // no next block
        put16(block + 2, 0) // block number zero
        put16(block + 4, 0) // one record in this block
        bytes[block + 6] = 0xBC.toByte()
        bytes[block + 7] = 0xA6.toByte() // GBK "鸡"
        bytes[block + 6 + 10] = 0x80.toByte()
        bytes[block + 6 + 11] = 0
        bytes[block + 6 + 12] = 0
        bytes[block + 6 + 13] = 100

        val header = parseParadoxTableHeader(bytes, bytes.size.toLong())
        assertTrue(header != null)
        assertFalse(header!!.encrypted)
        assertEquals(listOf(DbcMonsterEntry("鸡", 100)), readParadoxTable(bytes, header))
    }

    @Test fun missingMonsterDbDoesNotInventEntities() {
        val dir = Files.createTempDirectory("mir2-dbc-test").toFile()
        val loader = DbcLoader()
        assertFalse(loader.load(dir.absolutePath))
        assertTrue(loader.monsterList.isEmpty())
    }
}
