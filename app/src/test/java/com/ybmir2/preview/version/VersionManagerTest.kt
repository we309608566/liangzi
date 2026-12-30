package com.ybmir2.preview.version

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class VersionManagerTest {
    @Test
    fun scansOnlyReadableVersionDirectoriesWithMonsterDb() {
        val root = Files.createTempDirectory("mir2-versions").toFile()
        try {
            val v176 = File(root, "1.76")
            val dbc = File(v176, "dBc")
            assertTrue(dbc.mkdirs())
            File(dbc, "monster.db").writeBytes(byteArrayOf(0x03, 0x00))
            File(dbc, "magic.DB").writeBytes(byteArrayOf(0x03, 0x00))

            val incomplete = File(root, "1.80/DBC")
            assertTrue(incomplete.mkdirs())
            File(incomplete, "Magic.DB").writeBytes(byteArrayOf(0x03, 0x00))

            val manager = VersionManager(root, File(root, "public-client"))
            val versions = manager.scanVersionList()

            assertEquals(listOf("1.76"), versions.map { it.name })
            assertEquals("monster.db", versions.single().monsterDb.name)
            assertEquals("magic.DB", versions.single().magicDb?.name)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun missingMagicDbIsOptional() {
        val root = Files.createTempDirectory("mir2-version-no-magic").toFile()
        try {
            val dbc = File(root, "1.76/DBC")
            assertTrue(dbc.mkdirs())
            File(dbc, "Monster.DB").writeBytes(byteArrayOf(0x03, 0x00))

            val version = VersionManager(root).scanVersionList().single()
            assertEquals(null, version.magicDb)
        } finally {
            root.deleteRecursively()
        }
    }
}
