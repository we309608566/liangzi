package com.ybmir2.preview.asset

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Bounds-checked decoder for the Delphi client's 8-bit WIL image records.
 * Delphi's default 4-byte record alignment pads ShortString[40] from 41 to 44 bytes.
 */
class WilFrameDecoder {
    enum class RowLayout { PADDED_TO_4_BYTES, TIGHT }

    data class Header(
        val title: String,
        val imageCount: Int,
        val colorCount: Int,
        val paletteSize: Int,
        val versionFlag: Int,
        val headerSize: Int,
        val legacyHeader: Boolean
    )
    data class PaletteColor(val red: Int, val green: Int, val blue: Int)
    data class Frame(val width: Int, val height: Int, val hotX: Int, val hotY: Int, val indices: ByteArray)

    fun parseHeader(bytes: ByteArray): Header {
        require(bytes.size >= MODERN_HEADER_SIZE) { "WIL header is truncated" }
        val titleLength = bytes[0].toInt() and 0xff
        require(titleLength <= TITLE_CAPACITY) { "Invalid WIL short-string title length" }
        val title = bytes.copyOfRange(1, 1 + titleLength).toString(Charsets.ISO_8859_1)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val imageCount = buffer.getInt(INT_FIELDS_OFFSET)
        val colorCount = buffer.getInt(INT_FIELDS_OFFSET + 4)
        val paletteSize = buffer.getInt(INT_FIELDS_OFFSET + 8)
        val versionFlag = buffer.getInt(INT_FIELDS_OFFSET + 12)
        val legacy = versionFlag == 0
        require(imageCount >= 0) { "Negative WIL image count" }
        require(colorCount >= 0) { "Negative WIL color count" }
        require(paletteSize >= 0) { "Negative WIL palette size" }
        return Header(title, imageCount, colorCount, paletteSize, versionFlag,
            if (legacy) LEGACY_HEADER_SIZE else MODERN_HEADER_SIZE, legacy)
    }

    fun parsePalette(bytes: ByteArray, header: Header): List<PaletteColor> {
        require(header.headerSize.toLong() + PALETTE_BYTES <= bytes.size.toLong()) { "WIL palette is truncated" }
        return List(PALETTE_ENTRIES) { index ->
            val offset = header.headerSize + index * PALETTE_ENTRY_BYTES
            PaletteColor(bytes[offset + 2].toInt() and 0xff, bytes[offset + 1].toInt() and 0xff,
                bytes[offset].toInt() and 0xff)
        }
    }

    fun decodeEntry(entryBytes: ByteArray, rowLayout: RowLayout = RowLayout.PADDED_TO_4_BYTES): Frame {
        require(entryBytes.size >= IMAGE_INFO_SIZE) { "WIL image record header is truncated" }
        val buffer = ByteBuffer.wrap(entryBytes).order(ByteOrder.LITTLE_ENDIAN)
        val width = buffer.getShort(0).toInt()
        val height = buffer.getShort(2).toInt()
        val hotX = buffer.getShort(4).toInt()
        val hotY = buffer.getShort(6).toInt()
        require(width > 0 && height > 0) { "Invalid WIL frame dimensions" }
        val pixelCount = width.toLong() * height.toLong()
        require(pixelCount <= MAX_PIXELS) { "WIL frame exceeds pixel safety limit" }
        val stride = when (rowLayout) {
            RowLayout.PADDED_TO_4_BYTES -> ((width.toLong() + 3L) / 4L) * 4L
            RowLayout.TIGHT -> width.toLong()
        }
        require(IMAGE_INFO_SIZE.toLong() + stride * height.toLong() <= entryBytes.size.toLong()) {
            "WIL frame pixel data is truncated"
        }
        val pixels = ByteArray(pixelCount.toInt())
        for (sourceY in 0 until height) {
            val sourceOffset = IMAGE_INFO_SIZE + (sourceY.toLong() * stride).toInt()
            val targetY = height - 1 - sourceY
            System.arraycopy(entryBytes, sourceOffset, pixels, targetY * width, width)
        }
        return Frame(width, height, hotX, hotY, pixels)
    }

    /** Converts palette indices directly to Android ARGB pixels without an RGBA staging array. */
    fun toArgb(frame: Frame, palette: List<PaletteColor>): IntArray {
        require(palette.size >= PALETTE_ENTRIES) { "A 256-entry palette is required" }
        return IntArray(frame.indices.size) { index ->
            val colorIndex = frame.indices[index].toInt() and 0xff
            val color = palette[colorIndex]
            val alpha = if (colorIndex == 0) 0 else 0xff
            (alpha shl 24) or (color.red shl 16) or (color.green shl 8) or color.blue
        }
    }

    fun toRgba(frame: Frame, palette: List<PaletteColor>): ByteArray {
        require(palette.size >= PALETTE_ENTRIES) { "A 256-entry palette is required" }
        val rgba = ByteArray(frame.indices.size * 4)
        frame.indices.forEachIndexed { index, raw ->
            val colorIndex = raw.toInt() and 0xff
            val color = palette[colorIndex]
            val out = index * 4
            rgba[out] = color.red.toByte(); rgba[out + 1] = color.green.toByte()
            rgba[out + 2] = color.blue.toByte(); rgba[out + 3] = if (colorIndex == 0) 0 else 0xff.toByte()
        }
        return rgba
    }

    companion object {
        const val TITLE_CAPACITY = 40
        const val LEGACY_HEADER_SIZE = 56
        const val MODERN_HEADER_SIZE = 60
        const val INT_FIELDS_OFFSET = 44
        const val PALETTE_ENTRIES = 256
        const val PALETTE_ENTRY_BYTES = 4
        const val PALETTE_BYTES = PALETTE_ENTRIES * PALETTE_ENTRY_BYTES
        const val IMAGE_INFO_SIZE = 12
        const val MAX_PIXELS = 4L * 1024L * 1024L
        // Maximum padded 8-bit record size for the pixel cap and signed-16-bit height.
        const val MAX_FRAME_RECORD_BYTES = MAX_PIXELS + 3L * 32767L + IMAGE_INFO_SIZE
    }
}
