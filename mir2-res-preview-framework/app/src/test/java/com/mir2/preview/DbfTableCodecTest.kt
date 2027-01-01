package com.mir2.preview

import java.nio.charset.Charset
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DbfTableCodecTest {
    @Test
    fun decodesGbkDbfRowsAndProjectsMonsterFields() {
        val gbk = Charset.forName("GBK")
        fun b64(value: String, charset: Charset = Charsets.US_ASCII) =
            Base64.getEncoder().encodeToString(value.toByteArray(charset))

        val payload = listOf(
            "DBF1\t123\t4\t1",
            b64("Name") + "\tC\t24\t0",
            b64("Race") + "\tN\t3\t0",
            b64("RaceImg") + "\tN\t4\t0",
            b64("Appr") + "\tN\t4\t0",
            listOf(b64("骷髅精灵", gbk), b64("36"), b64("13"), b64("800")).joinToString("\t")
        ).joinToString("\n")

        val table = DbfTableCodec.parse(payload)
        assertEquals(123, table.languageDriver)
        assertEquals(1, table.rows.size)
        assertEquals("骷髅精灵", table.rows.single()["Name"])
        val entity = EntityItem.fromDbfRow(0, table.rows.single())
        assertEquals("骷髅精灵", entity.name)
        assertEquals(36, entity.race)
        assertEquals(13, entity.raceImg)
        assertEquals(800, entity.appearance)
    }


    @Test
    fun preservesEmptyDbfFieldsAsNullInsteadOfShiftingColumns() {
        fun b64(value: String) = Base64.getEncoder().encodeToString(value.toByteArray())
        val payload = listOf(
            "DBF1\\t87\\t2\\t1",
            b64("Name") + "\\tC\\t12\\t0",
            b64("Race") + "\\tN\\t3\\t0",
            "-\\t" + b64("36")
        ).joinToString("\\n")
        val row = DbfTableCodec.parse(payload).rows.single()
        assertEquals(null, row["Name"])
        assertEquals("36", row["Race"])
    }

    @Test
    fun rejectsUnknownLanguageDriverInsteadOfGuessingTextEncoding() {
        val payload = listOf(
            "DBF1\t255\t1\t1",
            Base64.getEncoder().encodeToString("Name".toByteArray()) + "\tC\t8\t0",
            Base64.getEncoder().encodeToString("Test".toByteArray())
        ).joinToString("\n")
        assertThrows(IllegalArgumentException::class.java) { DbfTableCodec.parse(payload) }
    }

    @Test
    fun rejectsTruncatedRowsAndMalformedColumnMetadata() {
        val payload = "DBF1\t87\t1\t1\nTmFtZQ==\tC\t8\t0"
        assertThrows(IllegalArgumentException::class.java) { DbfTableCodec.parse(payload) }
    }
}
