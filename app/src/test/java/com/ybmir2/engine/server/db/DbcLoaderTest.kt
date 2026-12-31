package com.ybmir2.engine.server.db

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files

class DbcLoaderTest {
    @Test fun recognizesParadoxHeaderWithoutGuessingFields() {
        val header = ByteArray(0x22)
        fun put16(offset: Int, value: Int) {
            header[offset] = value.toByte()
            header[offset + 1] = (value shr 8).toByte()
        }
        fun put32(offset: Int, value: Int) {
            put16(offset, value and 0xffff)
            put16(offset + 2, value ushr 16)
        }
        put16(0, 122)
        put16(2, 2048)
        header[4] = 2
        header[5] = 2
        put32(6, 570)
        header[0x21] = 28

        val parsed = parseParadoxTableHeader(header, 77040)
        assertEquals(570L, parsed?.recordCount)
        assertEquals(28, parsed?.fieldCount)
        assertEquals(122, parsed?.recordSize)
        assertEquals(2, parsed?.blockSizeKb)
    }

    @Test fun missingMonsterDbDoesNotInventEntities() {
        val dir = Files.createTempDirectory("mir2-dbc-test").toFile()
        val loader = DbcLoader()
        assertFalse(loader.load(dir.absolutePath))
        org.junit.Assert.assertTrue(loader.monsterList.isEmpty())
    }
}
