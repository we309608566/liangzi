package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.charset.Charset

class IniParserTest {
    @Test fun parsesGbkSectionsAndValuesWithoutInventingSchema() {
        val file = File.createTempFile("mir2-config", ".ini")
        try {
            file.writeText("[Magic]\r\nName=火球术\r\n;comment\r\n[Monster]\r\nCount=12\r\n", Charset.forName("GBK"))
            val entries = IniParser.parse(file)
            assertEquals(3, entries.size)
            assertEquals(IniEntry("Magic", "Name", "火球术"), entries[0])
            assertEquals(IniEntry("Monster", "Count", "12"), entries[2])
        } finally {
            file.delete()
        }
    }
}
