package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WilPaletteTest {
    @Test
    fun decodes768ByteRgbAndKeepsIndexZeroTransparent() {
        val bytes = ByteArray(768)
        bytes[3] = 10
        bytes[4] = 20
        bytes[5] = 30
        val palette = WilPalette.decode(bytes)
        assertEquals(0, palette[0])
        assertEquals(0xff0a141e.toInt(), palette[1])
    }

    @Test
    fun decodes1024ByteRgbQuadInBlueGreenRedOrder() {
        val bytes = ByteArray(1024)
        bytes[4] = 30
        bytes[5] = 20
        bytes[6] = 10
        bytes[7] = 255.toByte()
        val palette = WilPalette.decode(bytes)
        assertEquals(0, palette[0])
        assertEquals(0xff0a141e.toInt(), palette[1])
    }

    @Test
    fun rejectsEveryOtherExternalPalSize() {
        assertThrows(IllegalArgumentException::class.java) { WilPalette.decode(ByteArray(767)) }
        assertThrows(IllegalArgumentException::class.java) { WilPalette.decode(ByteArray(769)) }
        assertThrows(IllegalArgumentException::class.java) { WilPalette.decode(ByteArray(1023)) }
        assertThrows(IllegalArgumentException::class.java) { WilPalette.decode(ByteArray(1025)) }
    }
}
