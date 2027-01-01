package com.mir2.preview

import java.io.File
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exercises the exact optional Monster.DB shipped in we309608566/mir2/mirserver.
 * The finished deployment is a data sample only, never an authority for client logic.
 */
class Mir2RepositoryMonsterDbTest {
    @Test
    fun readsRepositoryMonsterDbAndProjectsUnmodifiedRaceAndAppearanceFields() {
        val encoded = javaClass.getResourceAsStream("/mir2-repository-Monster.DB.b64")!!
            .bufferedReader(Charsets.US_ASCII).use { it.readText() }
        val bytes = Base64.getMimeDecoder().decode(encoded)
        assertEquals(75_776, bytes.size)

        val file = File.createTempFile("mir2-repository-monster-", ".DB")
        try {
            file.writeBytes(bytes)
            val table = ParadoxDbReader.read(file)
            assertTrue(table.rows.isNotEmpty())
            assertEquals(table.declaredRecordCount.toInt(), table.rows.size)
            assertTrue(table.fieldNames.contains("Name"))
            assertTrue(table.fieldNames.contains("Race"))
            assertTrue(table.fieldNames.contains("RaceImg"))
            assertTrue(table.fieldNames.contains("Appr"))
            assertTrue(table.fieldNames.contains("Lvl"))

            val entities = table.rows.mapIndexed { index, row -> EntityItem.fromParadoxRow(index, row) }
            assertEquals(table.rows.size, entities.size)
            assertEquals(0, entities.first().recordIndex)
            assertTrue(entities.all { it.rawFields.isNotEmpty() })
            assertTrue(entities.any { !it.name.isNullOrBlank() })
            assertTrue(entities.any { it.race != null })
            assertTrue(entities.any { it.raceImg != null })
            assertTrue(entities.any { it.appearance != null })
            assertTrue(entities.any { it.level != null })

            val withRace = entities.first { it.race != null }
            assertEquals(
                withRace.rawFields.entries.first { it.key.equals("Race", true) }.value?.toIntOrNull(),
                withRace.race
            )
            val withAppearance = entities.first { it.appearance != null }
            assertEquals(
                withAppearance.rawFields.entries.first { it.key.equals("Appr", true) }.value?.toIntOrNull(),
                withAppearance.appearance
            )
            assertNotNull(table.charsetName)
            println("mir2/mirserver Monster.DB: version=${table.fileVersion}, codePage=${table.codePage}/${table.charsetName}, rows=${table.rows.size}, fields=${table.fieldNames}")
        } finally {
            file.delete()
        }
    }
    @Test
    fun readsRepositoryMagicDbAsOptionalServerMetadataOnly() {
        val encoded = javaClass.getResourceAsStream("/mir2-repository-Magic.DB.b64")!!
            .bufferedReader(Charsets.US_ASCII).use { it.readText() }
        val bytes = Base64.getMimeDecoder().decode(encoded)
        assertEquals(18_432, bytes.size)

        val file = File.createTempFile("mir2-repository-magic-", ".DB")
        try {
            file.writeBytes(bytes)
            val table = ParadoxDbReader.read(file)
            assertTrue(table.rows.isNotEmpty())
            assertEquals(table.declaredRecordCount.toInt(), table.rows.size)
            assertTrue(table.fieldNames.contains("MagID"))
            assertTrue(table.fieldNames.contains("MagName"))
            assertTrue(table.rows.any { !it["MagName"].isNullOrBlank() })
            // No client animation frame, timing or library mapping is inferred from this table.
            println("mir2/mirserver Magic.DB metadata only: version=${table.fileVersion}, codePage=${table.codePage}, rows=${table.rows.size}, fields=${table.fieldNames}")
        } finally {
            file.delete()
        }
    }

}
