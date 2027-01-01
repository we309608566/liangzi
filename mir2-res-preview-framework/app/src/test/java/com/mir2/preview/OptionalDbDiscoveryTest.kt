package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale

class OptionalDbDiscoveryTest {
    @Test
    fun discoversOptionalDbFilesInDataAndVersionedServerTrees() {
        val root = Files.createTempDirectory("mir2-db-discovery").toFile()
        try {
            val dataMonster = File(root, "Data/Monster.DB").apply {
                requireNotNull(parentFile).mkdirs()
                writeBytes(byteArrayOf(1))
            }
            val serverMagic = File(root, "Server/1.80/Mud2/DB/Magic.DB").apply {
                requireNotNull(parentFile).mkdirs()
                writeBytes(byteArrayOf(2))
            }
            val found = OptionalDbDiscovery.discover(root)
            assertEquals(setOf(dataMonster.canonicalFile, serverMagic.canonicalFile), found.map { it.canonicalFile }.toSet())
            assertEquals(dataMonster.canonicalFile, OptionalDbDiscovery.selectMonsterTable(root, found)?.canonicalFile)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun discoversServerDbEvenWhenClientDataDirectoryIsMissing() {
        val root = Files.createTempDirectory("mir2-server-db-only").toFile()
        try {
            val serverMonster = File(root, "Server/1.80/Mud2/DB/Monster.DB").apply {
                requireNotNull(parentFile).mkdirs()
                writeBytes(byteArrayOf(1))
            }
            val found = OptionalDbDiscovery.discover(root)
            assertEquals(listOf(serverMonster.canonicalFile), found.map { it.canonicalFile })
            assertEquals(serverMonster.canonicalFile, OptionalDbDiscovery.selectMonsterTable(root, found)?.canonicalFile)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun refusesToGuessBetweenMultipleServerMonsterTables() {
        val root = Files.createTempDirectory("mir2-db-ambiguous").toFile()
        try {
            File(root, "Data/Monster.DB").apply {
                requireNotNull(parentFile).mkdirs()
                writeBytes(byteArrayOf(0))
            }
            val first = File(root, "Server/1.76/Mud2/DB/Monster.DB").apply {
                requireNotNull(parentFile).mkdirs()
                writeBytes(byteArrayOf(1))
            }
            val second = File(root, "Server/1.85/Mud2/DB/Monster.DB").apply {
                requireNotNull(parentFile).mkdirs()
                writeBytes(byteArrayOf(2))
            }
            val found = OptionalDbDiscovery.discover(root)
            assertNull(OptionalDbDiscovery.selectMonsterTable(root, found))
            assertTrue(found.contains(first))
            assertTrue(found.contains(second))
        } finally {
            root.deleteRecursively()
        }
    }


    @Test
    fun discoversUppercaseMagicDbUnderTurkishDefaultLocale() {
        val root = Files.createTempDirectory("mir2-db-turkish-locale").toFile()
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale("tr", "TR"))
            val magic = File(root, "Data/MAGIC.DB").apply {
                requireNotNull(parentFile).mkdirs()
                writeBytes(byteArrayOf(3))
            }
            val found = OptionalDbDiscovery.discover(root)
            assertEquals(listOf(magic.canonicalFile), found.map { it.canonicalFile })
        } finally {
            Locale.setDefault(previous)
            root.deleteRecursively()
        }
    }

    @Test
    fun missingOptionalDbFilesAreNotAnError() {
        val root = Files.createTempDirectory("mir2-db-empty").toFile()
        try {
            assertTrue(OptionalDbDiscovery.discover(root).isEmpty())
            assertNull(OptionalDbDiscovery.selectMonsterTable(root, emptyList()))
        } finally {
            root.deleteRecursively()
        }
    }
    @Test
    fun prefersSingleServerMonsterTableOverDataCopy() {
        val root = Files.createTempDirectory("mir2-db-precedence").toFile()
        try {
            File(root, "Data/Monster.DB").apply {
                requireNotNull(parentFile).mkdirs()
                writeBytes(byteArrayOf(1))
            }
            val serverMonster = File(root, "Server/1.85/Mud2/DB/Monster.DB").apply {
                requireNotNull(parentFile).mkdirs()
                writeBytes(byteArrayOf(2))
            }
            val found = OptionalDbDiscovery.discover(root)
            assertEquals(serverMonster.canonicalFile, OptionalDbDiscovery.selectMonsterTable(root, found)?.canonicalFile)
        } finally {
            root.deleteRecursively()
        }
    }

}
