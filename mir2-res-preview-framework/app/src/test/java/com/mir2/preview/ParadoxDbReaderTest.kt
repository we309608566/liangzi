package com.mir2.preview

import java.io.File
import java.util.Base64
import org.junit.Assert.assertTrue
import org.junit.Test

class ParadoxDbReaderTest {
    private fun inspectFixture(resourceName: String): String {
        val encoded = javaClass.getResourceAsStream("/$resourceName")
            ?.bufferedReader(Charsets.US_ASCII)
            ?.use { it.readText() }
            ?: error("Missing test fixture: $resourceName")
        val file = File.createTempFile("mir2-paradox-", ".DB")
        return try {
            file.writeBytes(Base64.getDecoder().decode(encoded.trim()))
            ParadoxDbReader.inspect(file)
        } finally {
            file.delete()
        }
    }

    @Test
    fun readsMonsterDbRecordsAndSchema() {
        val summary = inspectFixture("Monster.DB.b64")
        assertTrue(summary, summary.contains("rows=570"))
        assertTrue(summary, summary.contains("fields="))
        assertTrue(summary, !summary.contains("first=no records"))
    }

    @Test
    fun readsMagicDbRecordsAndSchema() {
        val summary = inspectFixture("Magic.DB.b64")
        assertTrue(summary, summary.contains("rows=56"))
        assertTrue(summary, summary.contains("fields="))
        assertTrue(summary, !summary.contains("first=no records"))
    }
}
