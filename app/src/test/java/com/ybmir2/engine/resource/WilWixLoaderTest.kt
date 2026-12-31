package com.ybmir2.engine.resource

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile

class WilWixLoaderTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun decodesIndexedFrameAndSignedHotOffsets() {
        val root = temporaryFolder.newFolder()
        val library = writeSyntheticLibrary(root)
        val frame = WilWixLoader(root).decodeFrame(library, 0)

        assertEquals(2, frame.width)
        assertEquals(2, frame.height)
        assertEquals(-2, frame.hotX)
        assertEquals(3, frame.hotY)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), frame.indices)
        assertEquals(1024, frame.paletteRgbQuad.size)
    }

    @Test
    fun readsTightlyPackedOnePixelFrameWithoutCrossingItsWixBoundary() {
        val root = temporaryFolder.newFolder()
        val library = writeSyntheticLibrary(root)
        val frame = WilWixLoader(root).decodeFrame(library, 1)

        assertEquals(1, frame.width)
        assertEquals(1, frame.height)
        assertArrayEquals(byteArrayOf(255.toByte()), frame.indices)
    }

    @Test
    fun resolvesUppercaseExtensionsAndRejectsOutOfRangeFrame() {
        val root = temporaryFolder.newFolder()
        val library = writeSyntheticLibrary(root)
        val found = WilWixLoader(root).findLibrary("Hum")

        assertEquals(library.first, found?.first)
        assertEquals(library.second, found?.second)
        assertThrows(IllegalArgumentException::class.java) {
            WilWixLoader(root).decodeFrame(library, 2)
        }
    }

    private fun writeSyntheticLibrary(root: File): Pair<File, File> {
        val wilFile = File(root, "Hum.WIL")
        val wixFile = File(root, "Hum.WIX")
        val frame0Offset = 1080
        val frame1Offset = frame0Offset + 8 + 4

        RandomAccessFile(wilFile, "rw").use { wil ->
            wil.setLength(0)
            wil.write("#ILIB v1.0-WEMADE Entertainment inc.".toByteArray(Charsets.US_ASCII))
            wil.seek(40)
            writeIntLE(wil, 1)
            writeIntLE(wil, 2)
            writeIntLE(wil, 256)
            writeIntLE(wil, 1024)
            wil.seek(56)
            wil.write(ByteArray(1024))
            wil.seek(frame0Offset.toLong())
            writeShortLE(wil, 2)
            writeShortLE(wil, 2)
            writeShortLE(wil, -2)
            writeShortLE(wil, 3)
            wil.write(byteArrayOf(1, 2, 3, 4))
            wil.seek(frame1Offset.toLong())
            writeShortLE(wil, 1)
            writeShortLE(wil, 1)
            writeShortLE(wil, 0)
            writeShortLE(wil, 0)
            wil.write(255)
        }

        RandomAccessFile(wixFile, "rw").use { wix ->
            wix.setLength(0)
            wix.write("#INDX v1.0-WEMADE Entertainment inc.".toByteArray(Charsets.US_ASCII))
            wix.seek(44)
            writeIntLE(wix, 2)
            wix.seek(48)
            writeIntLE(wix, frame0Offset)
            writeIntLE(wix, frame1Offset)
        }
        return wilFile to wixFile
    }

    private fun writeIntLE(file: RandomAccessFile, value: Int) {
        file.writeInt(Integer.reverseBytes(value))
    }

    private fun writeShortLE(file: RandomAccessFile, value: Int) {
        file.writeShort(java.lang.Short.reverseBytes(value.toShort()).toInt())
    }
}
