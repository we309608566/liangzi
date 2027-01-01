package com.mir2.preview

import java.io.File
import java.nio.file.Files
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Exercises the Android WIL/WIX parser against the compact real Weapon3 frame fixture. */
class WilLibraryRealFrameTest {
    @Test
    fun readsRealWeapon3Rgb565FrameHeaderAndPhysicalRecordBoundary() {
        val wilBytes = javaClass.getResourceAsStream("/weapon3-rgb565-sample.wil.b64")!!.use {
            Base64.getDecoder().decode(it.bufferedReader(Charsets.US_ASCII).readText().trim())
        }
        val wixBytes = javaClass.getResourceAsStream("/weapon3-rgb565-sample.wix.b64")!!.use {
            Base64.getDecoder().decode(it.bufferedReader(Charsets.US_ASCII).readText().trim())
        }
        val directory = Files.createTempDirectory("mir2-real-weapon3").toFile()
        val wil = File(directory, "Weapon3.wil")
        val wix = File(directory, "Weapon3.wix")
        try {
            wil.writeBytes(wilBytes)
            wix.writeBytes(wixBytes)
            WilLibrary(wil, wix).use { library ->
                assertEquals(1, library.indexEntryCount)
                assertTrue(library.hasImage(0))
                val frame = library.frameInfo(0)
                assertEquals(17, frame.width)
                assertEquals(8, frame.height)
                assertEquals(33, frame.drawX)
                assertEquals(-20, frame.drawY)
                assertEquals(36, frame.rowStrideBytes)
                assertEquals(2, frame.bytesPerPixel)
                assertEquals(1080L, frame.offset)
            }
        } finally {
            directory.deleteRecursively()
        }
    }
    @Test
    fun parsesRealAnniversaryMon12AndMon14ActionFramesAcrossAllEightDirections() {
        val dataDirectory = System.getenv("MIR2_REAL_SAMPLE_DIR")
        org.junit.Assume.assumeTrue(
            "Real anniversary WIL sample directory is supplied by the CI LFS checkout",
            !dataDirectory.isNullOrBlank()
        )
        val root = File(dataDirectory!!)
        val cases = listOf(
            Triple("Mon12", 12, 110), // original MA12 + GetMonImg(Appr=110)
            Triple("Mon14", 13, 130)  // original MA14 + GetMonImg(Appr=130)
        )
        for ((libraryName, race, appearance) in cases) {
            val wil = File(root, "${libraryName}.wil")
            val wix = File(root, "${libraryName}.WIX")
            require(wil.isFile && wix.isFile) {
                "Missing real anniversary sample pair: $wil / $wix"
            }
            WilLibrary(wil, wix).use { library ->
                assertTrue("$libraryName should contain a substantial real index", library.indexEntryCount > 600)
                val actions = MonsterActionResolver.playableActions(
                    MonsterActionResolver.resolve(race, appearance)!!
                )
                for (direction in 0..7) {
                    for (action in actions) {
                        val spec = MonsterPreviewResolver.resolve(race, appearance, action, direction)
                            ?: error("No original action spec: $libraryName $action dir=$direction")
                        assertTrue(
                            "$libraryName $action dir=$direction start=${spec.frameStart} count=${spec.frameCount} index=${library.indexEntryCount}",
                            spec.frameStart >= 0 && spec.frameStart + spec.frameCount <= library.indexEntryCount
                        )
                        for (frameIndex in spec.frameStart until (spec.frameStart + spec.frameCount)) {
                            assertTrue(
                                "$libraryName $action dir=$direction has invalid real WIL frame $frameIndex",
                                library.hasValidFrame(frameIndex)
                            )
                        }
                        val decoded = library.decode(spec.frameStart).first
                        try {
                            assertTrue(decoded.width > 0 && decoded.height > 0)
                        } finally {
                            decoded.recycle()
                        }
                    }
                }
            }
        }
    }
}
