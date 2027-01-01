package com.mir2.preview

import java.io.File
import java.io.ByteArrayInputStream
import java.util.zip.InflaterInputStream
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WilSignatureTest {
    @Test
    fun decodesExactRealAnniversaryHumFrameWithEightByteRecordHeader() {
        // Extracted unchanged from we309608566/mir2 Actions artifact
        // mir2-hum-lfs-real-sample (Data/Hum.wil + Data/Hum.WIX).
        // Only the WIL/WIX counts were reduced to one to make a small fixture.
        val wilCompressed = javaClass.getResourceAsStream("/hum-anniversary-real-frame.wil.zlib.b64")!!
            .bufferedReader().use { it.readText().trim() }
        val wixBase64 = javaClass.getResourceAsStream("/hum-anniversary-real-frame.wix.b64")!!
            .bufferedReader().use { it.readText().trim() }
        val wilBytes = InflaterInputStream(
            ByteArrayInputStream(java.util.Base64.getDecoder().decode(wilCompressed))
        ).use { it.readBytes() }
        val wixBytes = java.util.Base64.getDecoder().decode(wixBase64)
        val wil = File.createTempFile("mir2-hum-anniversary-real-", ".wil")
        val wix = File.createTempFile("mir2-hum-anniversary-real-", ".wix")
        try {
            assertEquals(5348, wilBytes.size)
            assertEquals(52, wixBytes.size)
            wil.writeBytes(wilBytes)
            wix.writeBytes(wixBytes)
            WilLibrary(wil, wix).use { library ->
                assertEquals(1, library.indexEntryCount)
                assertTrue(library.hasValidFrame(0))
                val info = library.frameInfo(0)
                assertEquals(60, info.width)
                assertEquals(71, info.height)
                assertEquals(8, info.drawX)
                assertEquals(-48, info.drawY)
                assertEquals(60, info.rowStrideBytes)
                assertEquals(1, info.bytesPerPixel)
                val (bitmap, _) = library.decode(0)
                try {
                    assertEquals(0xffbda57b.toInt(), bitmap.getPixel(20, 70))
                    assertEquals(0, bitmap.getPixel(0, 70))
                } finally {
                    bitmap.recycle()
                }
            }
        } finally {
            wil.delete()
            wix.delete()
        }
    }

    @Test
    fun decodesRealHumOneByOneRecordUsingItsOneBytePhysicalPayload() {
        // Real Hum frame 604 is a 1x1 record whose next WIX offset is 9 bytes
        // after its start: 8-byte header + exactly one indexed pixel byte.
        val wilCompressed = javaClass.getResourceAsStream("/hum-anniversary-real-1x1.wil.zlib.b64")!!
            .bufferedReader().use { it.readText().trim() }
        val wixBase64 = javaClass.getResourceAsStream("/hum-anniversary-real-frame.wix.b64")!!
            .bufferedReader().use { it.readText().trim() }
        val wilBytes = InflaterInputStream(
            ByteArrayInputStream(java.util.Base64.getDecoder().decode(wilCompressed))
        ).use { it.readBytes() }
        val wixBytes = java.util.Base64.getDecoder().decode(wixBase64)
        val wil = File.createTempFile("mir2-hum-real-1x1-", ".wil")
        val wix = File.createTempFile("mir2-hum-real-1x1-", ".wix")
        try {
            assertEquals(1089, wilBytes.size)
            wil.writeBytes(wilBytes)
            wix.writeBytes(wixBytes)
            WilLibrary(wil, wix).use { library ->
                assertTrue(library.hasValidFrame(0))
                val info = library.frameInfo(0)
                assertEquals(1, info.width)
                assertEquals(1, info.height)
                assertEquals(1, info.rowStrideBytes)
                val (bitmap, _) = library.decode(0)
                try {
                    assertEquals(0xff942900.toInt(), bitmap.getPixel(0, 0))
                } finally {
                    bitmap.recycle()
                }
            }
        } finally {
            wil.delete()
            wix.delete()
        }
    }

    @Test
    fun rejectsWiliSignatureBeforeParsingStandardWilHeader() {
        val wil = File.createTempFile("mir2-wili-", ".wil")
        val wix = File.createTempFile("mir2-wili-", ".wix")
        try {
            val bytes = ByteArray(1080)
            "WILI".toByteArray(Charsets.US_ASCII).copyInto(bytes, 0)
            wil.writeBytes(bytes)
            wix.writeBytes(ByteArray(64))

            val failure = try {
                WilLibrary(wil, wix)
                null
            } catch (error: IllegalArgumentException) {
                error
            }
            assertNotNull(failure)
            assertTrue(failure!!.message.orEmpty().contains("WILI"))
        } finally {
            wil.delete()
            wix.delete()
        }
    }
    @Test
    fun rejectsWixiSignatureAfterValidWilHeader() {
        val wil = File.createTempFile("mir2-wixi-", ".wil")
        val wix = File.createTempFile("mir2-wixi-", ".wix")
        try {
            val wilBytes = ByteArray(1080)
            "#ILIB".toByteArray(Charsets.US_ASCII).copyInto(wilBytes, 0)
            val header = java.nio.ByteBuffer.wrap(wilBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            header.putInt(40, 1)
            header.putInt(44, 1)
            header.putInt(48, 256)
            header.putInt(52, 1024)
            wil.writeBytes(wilBytes)

            val wixBytes = ByteArray(64)
            "WIXI".toByteArray(Charsets.US_ASCII).copyInto(wixBytes, 0)
            wix.writeBytes(wixBytes)

            val failure = try {
                WilLibrary(wil, wix)
                null
            } catch (error: IllegalArgumentException) {
                error
            }
            assertNotNull(failure)
            assertTrue(failure!!.message.orEmpty().contains("WIXI"))
        } finally {
            wil.delete()
            wix.delete()
        }
    }

    @Test
    fun rejectsUnknownWilAndWixSignaturesInsteadOfTreatingThemAsStandardFiles() {
        val wil = File.createTempFile("mir2-unknown-signature-", ".wil")
        val wix = File.createTempFile("mir2-unknown-signature-", ".wix")
        try {
            val wilBytes = ByteArray(1080)
            "NOTWIL".toByteArray(Charsets.US_ASCII).copyInto(wilBytes, 0, 0, 5)
            val header = java.nio.ByteBuffer.wrap(wilBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            header.putInt(40, 1)
            header.putInt(44, 1)
            header.putInt(48, 256)
            header.putInt(52, 1024)
            wil.writeBytes(wilBytes)

            val wixBytes = ByteArray(52)
            "#INDX".toByteArray(Charsets.US_ASCII).copyInto(wixBytes, 0)
            val index = java.nio.ByteBuffer.wrap(wixBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            index.putInt(44, 1)
            index.putInt(48, 1080)
            wix.writeBytes(wixBytes)
            val wilFailure = try {
                WilLibrary(wil, wix)
                null
            } catch (error: IllegalArgumentException) { error }
            assertNotNull(wilFailure)
            assertTrue(wilFailure!!.message.orEmpty().contains("Unsupported WIL signature"))

            val standardWilBytes = ByteArray(1090)
            "WEMA1".toByteArray(Charsets.US_ASCII).copyInto(standardWilBytes, 0)
            val standardHeader = java.nio.ByteBuffer.wrap(standardWilBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            standardHeader.putInt(41, 1)
            standardHeader.putInt(45, 256)
            standardHeader.putInt(49, 1024)
            standardHeader.putInt(53, 1)
            wil.writeBytes(standardWilBytes)
            "NOTWIX".toByteArray(Charsets.US_ASCII).copyInto(wixBytes, 0, 0, 5)
            wix.writeBytes(wixBytes)
            val wixFailure = try {
                WilLibrary(wil, wix)
                null
            } catch (error: IllegalArgumentException) { error }
            assertNotNull(wixFailure)
            assertTrue(wixFailure!!.message.orEmpty().contains("Unsupported WIX signature"))
        } finally {
            wil.delete()
            wix.delete()
        }
    }

    @Test
    fun treatsOutOfFileAndTruncatedRecordOffsetsAsEmptySlots() {
        val wil = File.createTempFile("mir2-invalid-offset-", ".wil")
        val wix = File.createTempFile("mir2-invalid-offset-", ".wix")
        try {
            val wilBytes = ByteArray(1080)
            "#ILIB".toByteArray(Charsets.US_ASCII).copyInto(wilBytes, 0)
            val header = java.nio.ByteBuffer.wrap(wilBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            header.putInt(40, 1)
            header.putInt(44, 1)
            header.putInt(48, 256)
            header.putInt(52, 1024)
            wil.writeBytes(wilBytes)

            val wixBytes = ByteArray(52)
            "#INDX".toByteArray(Charsets.US_ASCII).copyInto(wixBytes, 0)
            val index = java.nio.ByteBuffer.wrap(wixBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            index.putInt(44, 1)
            index.putInt(48, 0xffffffff.toInt())
            wix.writeBytes(wixBytes)
            WilLibrary(wil, wix).use { library ->
                assertFalse(library.hasImage(0))
            }

            // Offset points at the first byte after the header/palette, but no record header remains.
            index.putInt(48, 1080)
            wix.writeBytes(wixBytes)
            WilLibrary(wil, wix).use { library ->
                assertFalse(library.hasImage(0))
            }
        } finally {
            wil.delete()
            wix.delete()
        }
    }

    @Test
    fun readsStandardWilWixHeadersAndPaletteEnd() {
        val wil = File.createTempFile("mir2-standard-", ".wil")
        val wix = File.createTempFile("mir2-standard-", ".wix")
        try {
            val wilBytes = ByteArray(1094)
            "WEMA1".toByteArray(Charsets.US_ASCII).copyInto(wilBytes, 0)
            val header = java.nio.ByteBuffer.wrap(wilBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            header.putInt(41, 1)
            header.putInt(45, 256)
            header.putInt(49, 1024)
            header.putInt(53, 1)
            header.putShort(1081, 1)
            header.putShort(1083, 1)
            header.putShort(1085, 0)
            header.putShort(1087, 0)
            wil.writeBytes(wilBytes)

            val wixBytes = ByteArray(53)
            "WEMA1".toByteArray(Charsets.US_ASCII).copyInto(wixBytes, 0)
            val index = java.nio.ByteBuffer.wrap(wixBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            index.putInt(41, 1)
            index.putInt(45, 1)
            index.putInt(49, 1081)
            wix.writeBytes(wixBytes)

            WilLibrary(wil, wix).use { library ->
                assertTrue(library.hasImage(0))
                val info = library.frameInfo(0)
                assertTrue(info.width == 1 && info.height == 1)
            }
        } finally {
            wil.delete()
            wix.delete()
        }
    }

    @Test
    fun acceptsValidatedRgb565FrameHeaderAndAlignedPayload() {
        val wil = File.createTempFile("mir2-rgb565-", ".wil")
        val wix = File.createTempFile("mir2-rgb565-", ".wix")
        try {
            val wilBytes = ByteArray(1092)
            "#ILIB".toByteArray(Charsets.US_ASCII).copyInto(wilBytes, 0)
            val header = java.nio.ByteBuffer.wrap(wilBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            header.putInt(40, 1)
            header.putInt(44, 1)
            header.putInt(48, 65536)
            header.putInt(52, 1024)
            header.putShort(1080, 1)
            header.putShort(1082, 1)
            header.putShort(1084, 0)
            header.putShort(1086, 0)
            wil.writeBytes(wilBytes)

            val wixBytes = ByteArray(52)
            "#INDX".toByteArray(Charsets.US_ASCII).copyInto(wixBytes, 0)
            val index = java.nio.ByteBuffer.wrap(wixBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            index.putInt(44, 1)
            index.putInt(48, 1080)
            wix.writeBytes(wixBytes)

            WilLibrary(wil, wix).use { library ->
                val info = library.frameInfo(0)
                assertTrue(info.width == 1 && info.height == 1)
            }
        } finally {
            wil.delete()
            wix.delete()
        }
    }

    @Test
    fun rejectsUnvalidatedSixteenBitColorCount() {
        val wil = File.createTempFile("mir2-16bit-", ".wil")
        val wix = File.createTempFile("mir2-16bit-", ".wix")
        try {
            val wilBytes = ByteArray(1080)
            "#ILIB".toByteArray(Charsets.US_ASCII).copyInto(wilBytes, 0)
            val header = java.nio.ByteBuffer.wrap(wilBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            header.putInt(40, 1)
            header.putInt(44, 1)
            header.putInt(48, 32768)
            header.putInt(52, 1024)
            wil.writeBytes(wilBytes)

            val wixBytes = ByteArray(52)
            "#INDX".toByteArray(Charsets.US_ASCII).copyInto(wixBytes, 0)
            val index = java.nio.ByteBuffer.wrap(wixBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            index.putInt(44, 1)
            index.putInt(48, 1080)
            wix.writeBytes(wixBytes)

            val failure = try {
                WilLibrary(wil, wix).use { it.decode(0) }
                null
            } catch (error: IllegalArgumentException) {
                error
            }
            assertNotNull(failure)
            assertTrue(failure!!.message.orEmpty().contains("color count"))
        } finally {
            wil.delete()
            wix.delete()
        }
    }


    @Test
    fun loadsSibling768ByteRgbPalWhenEmbeddedPaletteIsAbsent() {
        val wil = File.createTempFile("mir2-pal-rgb-", ".wil")
        val wix = File.createTempFile("mir2-pal-rgb-", ".wix")
        val pal = File(wil.parentFile, wil.nameWithoutExtension + ".PAL")
        try {
            writeIndexedPaletteFallbackFixture(wil, wix, paletteBytes = 0)
            val bytes = ByteArray(768)
            bytes[3] = 10
            bytes[4] = 20
            bytes[5] = 30
            pal.writeBytes(bytes)
            WilLibrary(wil, wix).use { library ->
                assertEquals(0, library.paletteColor(0))
                assertEquals(0xff0a141e.toInt(), library.paletteColor(1))
            }
        } finally {
            wil.delete()
            wix.delete()
            pal.delete()
        }
    }

    @Test
    fun loadsSibling1024ByteRgbQuadPalWhenEmbeddedPaletteIsAbsent() {
        val wil = File.createTempFile("mir2-pal-quad-", ".wil")
        val wix = File.createTempFile("mir2-pal-quad-", ".wix")
        val pal = File(wil.parentFile, wil.nameWithoutExtension + ".pal")
        try {
            writeIndexedPaletteFallbackFixture(wil, wix, paletteBytes = 0)
            val bytes = ByteArray(1024)
            bytes[4] = 30
            bytes[5] = 20
            bytes[6] = 10
            bytes[7] = 255.toByte()
            pal.writeBytes(bytes)
            WilLibrary(wil, wix).use { library ->
                assertEquals(0xff0a141e.toInt(), library.paletteColor(1))
            }
        } finally {
            wil.delete()
            wix.delete()
            pal.delete()
        }
    }

    @Test
    fun prefersEmbeddedPaletteAndRejectsInvalidExternalPalSize() {
        val wil = File.createTempFile("mir2-pal-embedded-", ".wil")
        val wix = File.createTempFile("mir2-pal-embedded-", ".wix")
        val pal = File(wil.parentFile, wil.nameWithoutExtension + ".pal")
        try {
            writeIndexedPaletteFallbackFixture(wil, wix, paletteBytes = 1024)
            val embedded = ByteArray(1024)
            embedded[4] = 30
            embedded[5] = 20
            embedded[6] = 10
            java.io.RandomAccessFile(wil, "rw").use { file ->
                file.seek(56L)
                file.write(embedded)
            }
            val external = ByteArray(768)
            external[3] = 99
            external[4] = 88
            external[5] = 77
            pal.writeBytes(external)
            WilLibrary(wil, wix).use { library ->
                assertEquals(0xff0a141e.toInt(), library.paletteColor(1))
            }

            java.io.RandomAccessFile(wil, "rw").use { file ->
                file.seek(52L)
                file.write(byteArrayOf(0, 0, 0, 0))
            }
            pal.writeBytes(ByteArray(767))
            val failure = try {
                WilLibrary(wil, wix)
                null
            } catch (error: IllegalArgumentException) {
                error
            }
            assertNotNull(failure)
            assertTrue(failure!!.message.orEmpty().contains("Unsupported PAL size"))
        } finally {
            wil.delete()
            wix.delete()
            pal.delete()
        }
    }

    private fun writeIndexedPaletteFallbackFixture(wil: File, wix: File, paletteBytes: Int) {
        val wilBytes = ByteArray(1094)
        "#ILIB".toByteArray(Charsets.US_ASCII).copyInto(wilBytes, 0)
        val header = java.nio.ByteBuffer.wrap(wilBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        header.putInt(40, 1)
        header.putInt(44, 1)
        header.putInt(48, 256)
        header.putInt(52, paletteBytes)
        header.putShort(1080, 1)
        header.putShort(1082, 1)
        header.putShort(1084, 0)
        header.putShort(1086, 0)
        wilBytes[1088] = 1
        wil.writeBytes(wilBytes)

        val wixBytes = ByteArray(52)
        "#INDX".toByteArray(Charsets.US_ASCII).copyInto(wixBytes, 0)
        val index = java.nio.ByteBuffer.wrap(wixBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        index.putInt(44, 1)
        index.putInt(48, 1080)
        wix.writeBytes(wixBytes)
    }

    @Test
    fun validatesRealAnniversaryWeapon3Rgb565FrameRecord() {
        val wilBase64 = javaClass.getResourceAsStream("/weapon3-rgb565-sample.wil.b64")!!
            .bufferedReader().use { it.readText().trim() }
        val wixBase64 = javaClass.getResourceAsStream("/weapon3-rgb565-sample.wix.b64")!!
            .bufferedReader().use { it.readText().trim() }
        val wil = File.createTempFile("mir2-weapon3-real-", ".wil")
        val wix = File.createTempFile("mir2-weapon3-real-", ".wix")
        try {
            wil.writeBytes(java.util.Base64.getDecoder().decode(wilBase64))
            wix.writeBytes(java.util.Base64.getDecoder().decode(wixBase64))
            WilLibrary(wil, wix).use { library ->
                assertEquals(1, library.indexEntryCount)
                assertTrue(library.hasImage(0))
                val info = library.frameInfo(0)
                assertEquals(17, info.width)
                assertEquals(8, info.height)
                assertEquals(33, info.drawX)
                assertEquals(-20, info.drawY)
            }
            assertEquals(0xffb59673.toInt(), WilFormat.rgb565ToArgb(0xb4ae))
        } finally {
            wil.delete()
            wix.delete()
        }
    }

    @Test
    fun rejectsAmbiguousCaseInsensitiveSiblingPalFiles() {
        val wil = File.createTempFile("mir2-pal-ambiguous-", ".wil")
        val wix = File.createTempFile("mir2-pal-ambiguous-", ".wix")
        val palUpper = File(wil.parentFile, wil.nameWithoutExtension + ".PAL")
        val palLower = File(wil.parentFile, wil.nameWithoutExtension + ".pal")
        try {
            writeIndexedPaletteFallbackFixture(wil, wix, paletteBytes = 0)
            palUpper.writeBytes(ByteArray(768))
            palLower.writeBytes(ByteArray(1024))
            val failure = try {
                WilLibrary(wil, wix)
                null
            } catch (error: IllegalArgumentException) {
                error
            }
            assertNotNull(failure)
            assertTrue(failure!!.message.orEmpty().contains("Ambiguous sibling .PAL"))
        } finally {
            wil.delete()
            wix.delete()
            palUpper.delete()
            palLower.delete()
        }
    }

}
