package com.mir2.preview

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetPathResolverTest {
    @Test
    fun resolvesOriginalRelativePathsAcrossCaseDifferences() {
        val root = Files.createTempDirectory("mir2-assets").toFile()
        val dir = root.resolve("graphics/monster")
        assertEquals(true, dir.mkdirs())
        val wil = dir.resolve("1000.WIL").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val wix = dir.resolve("1000.WIX").apply { writeBytes(byteArrayOf(4, 5, 6)) }

        val resolved = AssetPathResolver.resolveWilWix(root, "Graphics/Monster/1000.wil")!!
        assertEquals(wil.canonicalFile, resolved.first.canonicalFile)
        assertEquals(wix.canonicalFile, resolved.second.canonicalFile)
    }

    @Test
    fun rejectsTraversalAbsolutePathsAndIncompletePairs() {
        val root = Files.createTempDirectory("mir2-assets-invalid").toFile()
        assertNull(AssetPathResolver.resolveWilWix(root, "../outside.wil"))
        assertNull(AssetPathResolver.resolveWilWix(root, "/storage/outside.wil"))
        assertNull(AssetPathResolver.resolveWilWix(root, "\\\\storage\\\\outside.wil"))

        val dir = root.resolve("Data").apply { mkdirs() }
        dir.resolve("Mon1.wil").writeBytes(byteArrayOf(1))
        assertNull(AssetPathResolver.resolveWilWix(root, "Data/Mon1.wil"))
    }
    @Test
    fun rejectsAmbiguousCaseInsensitiveNamesInsteadOfPickingArbitrarily() {
        val root = Files.createTempDirectory("mir2-assets-ambiguous").toFile()
        val dir = root.resolve("Data").apply { mkdirs() }
        dir.resolve("MON1.wil").writeBytes(byteArrayOf(1))
        dir.resolve("mon1.WIL").writeBytes(byteArrayOf(2))
        dir.resolve("Mon1.wix").writeBytes(byteArrayOf(3))
        assertNull(AssetPathResolver.resolveWilWix(root, "data/Mon1.wil"))
    }

    @Test
    fun rejectsAmbiguousWixSiblings() {
        val root = Files.createTempDirectory("mir2-assets-wix-ambiguous").toFile()
        val dir = root.resolve("Data").apply { mkdirs() }
        dir.resolve("Mon1.wil").writeBytes(byteArrayOf(1))
        dir.resolve("Mon1.wix").writeBytes(byteArrayOf(2))
        dir.resolve("mon1.WIX").writeBytes(byteArrayOf(3))
        assertNull(AssetPathResolver.resolveWilWix(root, "Data/Mon1.wil"))
    }

}
