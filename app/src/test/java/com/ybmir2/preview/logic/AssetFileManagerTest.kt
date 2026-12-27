package com.ybmir2.preview.logic

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetFileManagerTest {
    @Test fun scansCanonicalDataAndSupportedSplitEquipmentOnly() {
        val root = Files.createTempDirectory("mir2-assets").toFile()
        try {
            val data = root.resolve("Data").apply { mkdirs() }
            val human = root.resolve("Graphics/Human").apply { mkdirs() }
            val weapon = root.resolve("Graphics/Weapon").apply { mkdirs() }
            val backup = root.resolve("Backup/Data").apply { mkdirs() }

            fun pair(dir: java.io.File, name: String, wixName: String = "$name.wix") {
                dir.resolve("$name.wil").writeBytes(byteArrayOf(1))
                dir.resolve(wixName).writeBytes(byteArrayOf(1))
            }
            pair(data, "Magic")
            pair(data, "Mon1", "MON1.WIX")
            pair(human, "50")
            pair(weapon, "100")
            pair(backup, "ShouldNotLoad")
            data.resolve("Unpaired.wil").writeBytes(byteArrayOf(1))
            data.resolve("nested").mkdirs()
            pair(data.resolve("nested"), "Nested")

            val libraries = AssetFileManager(root).scanLibraries()
            assertEquals(listOf("100", "50", "Magic", "Mon1"), libraries.map { it.name })
            assertTrue(libraries.all { it.wil.parentFile == it.wix.parentFile })
            assertTrue(libraries.none { it.wil.path.contains("Backup") || it.wil.path.contains("nested") })
        } finally {
            root.deleteRecursively()
        }
    }
}
