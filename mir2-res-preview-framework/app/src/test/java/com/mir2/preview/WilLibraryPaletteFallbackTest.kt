package com.mir2.preview

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class WilLibraryPaletteFallbackTest {
    @Test
    fun loadsSibling768ByteRgbPaletteWhenEmbeddedPaletteIsAbsent() {
        withSample { wil, wix, pal ->
            val bytes = ByteArray(768)
            bytes[3] = 10
            bytes[4] = 20
            bytes[5] = 30
            pal.writeBytes(bytes)

            WilLibrary(wil, wix).use { library ->
                assertEquals(0, library.paletteColor(0))
                assertEquals(0xff0a141e.toInt(), library.paletteColor(1))
            }
        }
    }

    @Test
    fun loadsSibling1024ByteRgbQuadPaletteWhenEmbeddedPaletteIsAbsent() {
        withSample { wil, wix, pal ->
            val bytes = ByteArray(1024)
            bytes[4] = 30
            bytes[5] = 20
            bytes[6] = 10
            bytes[7] = 0xff.toByte()
            pal.writeBytes(bytes)

            WilLibrary(wil, wix).use { library ->
                assertEquals(0, library.paletteColor(0))
                assertEquals(0xff0a141e.toInt(), library.paletteColor(1))
            }
        }
    }

    @Test
    fun rejectsSiblingPalFilesOutsideTheTwoSupportedSizes() {
        withSample { wil, wix, pal ->
            pal.writeBytes(ByteArray(769))
            val error = org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
                WilLibrary(wil, wix).use { }
            }
            org.junit.Assert.assertTrue(error.message!!.contains("Unsupported PAL size: 769"))
        }
    }

    private fun withSample(
        block: (wil: File, wix: File, pal: File) -> Unit
    ) {
        val dir = Files.createTempDirectory("mir2-pal-fallback").toFile()
        try {
            val wil = File(dir, "Mon1.wil")
            val wix = File(dir, "Mon1.wix")
            val pal = File(dir, "Mon1.pal")

            // Minimal #ILIB header with no embedded palette and one record at byte 1080.
            val wilBytes = ByteArray(1090)
            "#ILIB".toByteArray(Charsets.US_ASCII).copyInto(wilBytes, 0)
            ByteBuffer.wrap(wilBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(40, 1)      // btVersion != 0 -> 8-byte image record header
                putInt(44, 1)      // one image
                putInt(48, 256)    // indexed 8-bit palette
                putInt(52, 0)      // no embedded palette
                putShort(1080, 2.toShort())  // width
                putShort(1082, 1.toShort())  // height
                putShort(1084, 0.toShort())  // px
                putShort(1086, 0.toShort())  // py
                put(1088, 0.toByte())
                put(1089, 1.toByte())
            }
            wil.writeBytes(wilBytes)

            // Minimal #INDX with one physical offset.
            val wixBytes = ByteArray(52)
            "#INDX".toByteArray(Charsets.US_ASCII).copyInto(wixBytes, 0)
            ByteBuffer.wrap(wixBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(44, 1)
                putInt(48, 1080)
            }
            wix.writeBytes(wixBytes)

            block(wil, wix, pal)
        } finally {
            dir.deleteRecursively()
        }
    }
}
