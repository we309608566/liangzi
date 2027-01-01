package com.mir2.preview

import java.io.File
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Exact binary fixtures from we309608566/mir2-heroes/MirServer/Mud2/DB.
 * Monster.DB Git blob: f6a7e2041fc6126ffda4071d9095f32ce500afbc
 * Magic.DB Git blob: a6234f9acedad733355a66312bfce964f3eaf44f
 * This finished server deployment is used only as the DB sample source, not as client-logic authority.
 */
class ParadoxDbReaderTest {
    private fun fixtureFile(resourceName: String): File {
        val encoded = javaClass.getResourceAsStream("/$resourceName")
            ?.bufferedReader(Charsets.US_ASCII)
            ?.use { it.readText() }
            ?: error("Missing test fixture: $resourceName")
        return File.createTempFile("mir2-paradox-", ".DB").apply {
            writeBytes(Base64.getMimeDecoder().decode(encoded))
        }
    }

    @Test
    fun readsMonsterDbAndProjectsEntityItems() {
        val file = fixtureFile("Monster.DB.b64")
        try {
            assertEquals(28_672L, file.length())
            val table = ParadoxDbReader.read(file)
            assertEquals(949, table.codePage)
            assertTrue(table.charsetName.contains("949"))
            println("Monster.DB: version=${table.fileVersion}, rows=${table.rows.size}, fields=${table.fieldNames}")
            assertEquals(278, table.rows.size)
            assertEquals(table.declaredRecordCount.toInt(), table.rows.size)
            assertTrue(table.rows.isNotEmpty())
            assertTrue(table.rows.any { !it["Name"].isNullOrBlank() })
            assertTrue(table.fieldNames.contains("Name"))
            assertTrue(table.fieldNames.contains("Race"))
            assertTrue(table.fieldNames.contains("RaceImg"))
            assertTrue(table.fieldNames.contains("Appr"))
            assertTrue(table.fieldNames.contains("Lvl"))

            val entities = table.rows.mapIndexed { index, row -> EntityItem.fromParadoxRow(index, row) }
            assertEquals(table.rows.size, entities.size)
            assertEquals(0, entities.first().recordIndex)
            assertNotNull(entities.first().name)
            assertTrue(entities.any { it.race != null })
            assertTrue(entities.any { it.raceImg != null })
            assertTrue(entities.any { it.appearance != null })
            assertTrue(entities.any { it.level != null })
            assertTrue(entities.all { it.rawFields.isNotEmpty() })

            val mappedRace = entities.first { it.race != null }
            val originalRace = mappedRace.rawFields.entries
                .first { it.key.equals("Race", ignoreCase = true) }.value?.toIntOrNull()
            assertEquals(originalRace, mappedRace.race)
            val mappedAppearance = entities.first { it.appearance != null }
            val originalAppearance = mappedAppearance.rawFields.entries
                .first { it.key.equals("Appr", ignoreCase = true) }.value?.toIntOrNull()
            assertEquals(originalAppearance, mappedAppearance.appearance)
        } finally {
            file.delete()
        }
    }

    @Test
    fun readsMagicDbSchemaWithoutUsingItAsClientActionData() {
        val file = fixtureFile("Magic.DB.b64")
        try {
            assertEquals(12_288L, file.length())
            val table = ParadoxDbReader.read(file)
            assertEquals(949, table.codePage)
            assertTrue(table.charsetName.contains("949"))
            println("Magic.DB: version=${table.fileVersion}, rows=${table.rows.size}, fields=${table.fieldNames}")
            assertEquals(130, table.rows.size)
            assertEquals(table.declaredRecordCount.toInt(), table.rows.size)
            assertTrue(table.rows.isNotEmpty())
            assertTrue(table.rows.any { !it["MagName"].isNullOrBlank() })
            assertTrue(table.fieldNames.contains("MagID"))
            assertTrue(table.fieldNames.contains("MagName"))
        } finally {
            file.delete()
        }
    }
}
