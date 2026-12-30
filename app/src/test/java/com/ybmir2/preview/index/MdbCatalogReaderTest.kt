package com.ybmir2.preview.index

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Test

class MdbCatalogReaderTest {
    @Test
    fun readsReferenceMagicAndMonsterTablesWhenFixtureIsProvided() {
        val path = System.getenv("MIR2_REFERENCE_MDB")
        assumeTrue("Reference MDB fixture is supplied by CI", !path.isNullOrBlank())
        val result = MdbCatalogReader().load(File(path!!).parentFile)
        assertEquals(92, result.magic.size)
        assertEquals(323, result.monsters.size)
        assertFalse(result.magic.any { it.name.isBlank() })
        assertEquals("Entrapment", result.magic.first().name)
        assertEquals(47, result.magic.first().magId)
        assertEquals(47, result.magic.first().effect)
        assertFalse(result.monsters.any { it.name.isBlank() })
        assertEquals("Zumataurus", result.monsters.first().name)
        assertEquals(63, result.monsters.first().appr)
    }

    @Test
    fun reportsMissingDatabaseInsteadOfReturningEmptyCatalog() {
        val missingRoot = File(System.getProperty("java.io.tmpdir"), "ybmir2-missing-db-fixture")
        try {
            MdbCatalogReader().load(missingRoot)
            throw AssertionError("Expected missing database to be reported")
        } catch (expected: IllegalArgumentException) {
            assertEquals(true, expected.message!!.contains("Database.mdb"))
        }
    }
}
