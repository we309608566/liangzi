package com.ybmir2.preview.asset

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WilFrameDecoderTest {
    private val decoder = WilFrameDecoder()

    @Test fun parsesAlignedDelphiHeaderAndPaletteOffset() {
        val bytes = ByteArray(WilFrameDecoder.MODERN_HEADER_SIZE + WilFrameDecoder.PALETTE_BYTES)
        bytes[0] = 6
        "WEMADE".toByteArray().copyInto(bytes, 1)
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        b.putInt(44, 120); b.putInt(48, 256); b.putInt(52, 1024); b.putInt(56, 1)
        bytes[60] = 7; bytes[61] = 8; bytes[62] = 9
        val header = decoder.parseHeader(bytes)
        assertEquals(60, header.headerSize)
        assertEquals(120, header.imageCount)
        assertEquals(WilFrameDecoder.PaletteColor(9, 8, 7), decoder.parsePalette(bytes, header)[0])
    }

    @Test fun identifiesLegacyHeaderUsingDelphiZeroVersionFlagRule() {
        val bytes = ByteArray(WilFrameDecoder.MODERN_HEADER_SIZE)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putInt(44, 4).putInt(56, 0)
        val header = decoder.parseHeader(bytes)
        assertEquals(true, header.legacyHeader)
        assertEquals(56, header.headerSize)
    }

    @Test fun decodesPaddedRowsAndPreservesHotspot() {
        val bytes = ByteArray(WilFrameDecoder.IMAGE_INFO_SIZE + 8)
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        b.putShort(0, 3); b.putShort(2, 2); b.putShort(4, -2); b.putShort(6, 5)
        bytes[12] = 4; bytes[13] = 5; bytes[14] = 6; bytes[15] = 99
        bytes[16] = 1; bytes[17] = 2; bytes[18] = 3; bytes[19] = 99
        val frame = decoder.decodeEntry(bytes)
        assertEquals(3, frame.width); assertEquals(-2, frame.hotX); assertEquals(5, frame.hotY)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 6), frame.indices)
    }

    @Test fun rejectsTruncatedFrameAndUnsafeDimensions() {
        val short = ByteArray(15)
        ByteBuffer.wrap(short).order(ByteOrder.LITTLE_ENDIAN).putShort(0, 4).putShort(2, 2)
        assertThrows(IllegalArgumentException::class.java) { decoder.decodeEntry(short) }
        val huge = ByteArray(12)
        ByteBuffer.wrap(huge).order(ByteOrder.LITTLE_ENDIAN).putShort(0, Short.MAX_VALUE).putShort(2, Short.MAX_VALUE)
        assertThrows(IllegalArgumentException::class.java) { decoder.decodeEntry(huge) }
    }

    @Test fun rejectsFramesAboveFourMillionPixelsBeforeAllocatingPixelBuffer() {
        val header = ByteArray(WilFrameDecoder.IMAGE_INFO_SIZE)
        ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(0, 2048).putShort(2, 2049)
        assertThrows(IllegalArgumentException::class.java) { decoder.decodeEntry(header) }
    }

    @Test fun convertsPaletteIndicesDirectlyToArgb() {
        val frame = WilFrameDecoder.Frame(2, 1, 0, 0, byteArrayOf(0, 1))
        val palette = List(256) { WilFrameDecoder.PaletteColor(it, it + 1, it + 2) }
        assertEquals(0x00000102, decoder.toArgb(frame, palette)[0])
        assertEquals(0xff010203.toInt(), decoder.toArgb(frame, palette)[1])
    }

    @Test fun paletteIndexZeroIsTransparent() {
        val frame = WilFrameDecoder.Frame(2, 1, 0, 0, byteArrayOf(0, 1))
        val palette = List(256) { WilFrameDecoder.PaletteColor(it, it, it) }
        val rgba = decoder.toRgba(frame, palette)
        assertEquals(0, rgba[3].toInt()); assertEquals(255, rgba[7].toInt() and 0xff)
    }
}
