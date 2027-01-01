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
}
