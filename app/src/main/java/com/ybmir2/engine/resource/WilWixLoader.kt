package com.ybmir2.engine.resource

import java.io.File
import java.io.RandomAccessFile

/**
 * Provisional random-access reader for the WEMADE indexed WIL/WIX layout.
 *
 * The real Data/Hum.WIX index header and offsets have been inspected, but its
 * paired WIL is stored in Git LFS and its object bytes have not yet been read.
 * Frame-record and palette offsets therefore remain provisional until checked
 * against the actual WIL object. Unit tests use synthetic files only.
 *
 * Pixel bytes are palette indices. Palette entries are returned as the original
 * 4-byte RGBQUAD data; color/alpha interpretation is intentionally left to the
 * renderer rather than guessed here.
 */
data class IndexedWilFrame(
    val width: Int,
    val height: Int,
    val hotX: Int,
    val hotY: Int,
    val indices: ByteArray,
    val paletteRgbQuad: ByteArray
)

class WilWixLoader(private val dataRoot: File = File("/storage/emulated/0/mir2/Data")) {
    fun findLibrary(baseName: String): Pair<File, File>? {
        val wil = findIgnoreCase("$baseName.wil") ?: return null
        val wix = findIgnoreCase("$baseName.wix") ?: return null
        return wil to wix
    }

    /**
     * Reads one indexed frame without loading the whole WIL file into memory.
     * WIX stores a little-endian frame count at byte 44 and offsets from byte 48.
     * WIL stores the same count at byte 44, then a 256-entry/1024-byte palette
     * description, palette bytes at byte 56, and frame records at WIX offsets.
     */
    fun decodeFrame(library: Pair<File, File>, index: Int): IndexedWilFrame {
        require(index >= 0) { "Frame index must be non-negative" }
        val wilFile = library.first
        val wixFile = library.second
        require(wilFile.isFile && wixFile.isFile) { "WIL/WIX library files are missing" }

        RandomAccessFile(wilFile, "r").use { wil ->
            RandomAccessFile(wixFile, "r").use { wix ->
                requireHeader(wil, WIL_SIGNATURE, "WIL")
                requireHeader(wix, WIX_SIGNATURE, "WIX")
                require(wil.length() >= PALETTE_OFFSET + PALETTE_BYTES) { "WIL palette/header is truncated" }
                require(wix.length() >= INDEX_TABLE_OFFSET) { "WIX header is truncated" }

                val versionFlag = readIntLE(wil, VERSION_FLAG_OFFSET)
                val recordHeaderBytes = if (versionFlag == 0) LEGACY_FRAME_HEADER_BYTES else FRAME_HEADER_BYTES
                val wilCount = readIntLE(wil, FRAME_COUNT_OFFSET)
                val wixCount = readIntLE(wix, FRAME_COUNT_OFFSET)
                require(wilCount > 0 && wilCount == wixCount) {
                    "WIL/WIX frame count mismatch: $wilCount vs $wixCount"
                }
                require(index < wilCount) { "Frame index $index is outside 0 until $wilCount" }

                val colorCount = readIntLE(wil, COLOR_COUNT_OFFSET)
                val paletteSize = readIntLE(wil, PALETTE_SIZE_OFFSET)
                require(colorCount == PALETTE_COLORS && paletteSize == PALETTE_BYTES.toInt()) {
                    "Unsupported WIL palette: colors=$colorCount bytes=$paletteSize"
                }
                require(wix.length() >= INDEX_TABLE_OFFSET + wilCount.toLong() * 4L) {
                    "WIX offset table is truncated"
                }

                val frameOffset = readIntLE(wix, INDEX_TABLE_OFFSET + index.toLong() * 4L).toLong() and 0xffffffffL
                val frameLimit = if (index + 1 < wilCount) {
                    readIntLE(wix, INDEX_TABLE_OFFSET + (index + 1).toLong() * 4L).toLong() and 0xffffffffL
                } else {
                    wil.length()
                }
                val payloadStart = PALETTE_OFFSET + PALETTE_BYTES
                require(frameOffset >= payloadStart && frameOffset < frameLimit && frameLimit <= wil.length()) {
                    "Invalid WIX frame boundary: index=$index offset=$frameOffset limit=$frameLimit"
                }
                require(frameLimit - frameOffset >= recordHeaderBytes) { "Frame $index header is truncated" }

                wil.seek(frameOffset)
                val width = readShortLE(wil).toInt()
                val height = readShortLE(wil).toInt()
                val hotX = readShortLE(wil).toInt()
                val hotY = readShortLE(wil).toInt()
                require(width in 1..MAX_DIMENSION && height in 1..MAX_DIMENSION) {
                    "Invalid frame dimensions at $index: ${width}x$height"
                }
                val pixelCount = width.toLong() * height.toLong()
                require(pixelCount <= MAX_FRAME_PIXELS && recordHeaderBytes + pixelCount <= frameLimit - frameOffset) {
                    "Frame $index pixel payload exceeds its WIX boundary"
                }

                val indices = ByteArray(pixelCount.toInt())
                wil.seek(frameOffset + recordHeaderBytes)
                wil.readFully(indices)
                val palette = ByteArray(PALETTE_BYTES.toInt())
                wil.seek(PALETTE_OFFSET)
                wil.readFully(palette)
                return IndexedWilFrame(width, height, hotX, hotY, indices, palette)
            }
        }
    }

    private fun findIgnoreCase(name: String): File? {
        val exact = File(dataRoot, name)
        if (exact.isFile) return exact
        return dataRoot.listFiles()?.firstOrNull { it.isFile && it.name.equals(name, ignoreCase = true) }
    }

    private fun requireHeader(file: RandomAccessFile, signature: String, label: String) {
        require(file.length() >= signature.length) { "$label header is truncated" }
        val bytes = ByteArray(signature.length)
        file.seek(0)
        file.readFully(bytes)
        require(String(bytes, Charsets.US_ASCII) == signature) { "Unsupported $label signature" }
    }

    private fun readIntLE(file: RandomAccessFile, offset: Long): Int {
        file.seek(offset)
        return Integer.reverseBytes(file.readInt())
    }

    private fun readShortLE(file: RandomAccessFile): Short = java.lang.Short.reverseBytes(file.readShort())

    private companion object {
        const val WIL_SIGNATURE = "#ILIB v1.0-WEMADE Entertainment inc."
        const val WIX_SIGNATURE = "#INDX v1.0-WEMADE Entertainment inc."
        const val VERSION_FLAG_OFFSET = 40L
        const val FRAME_COUNT_OFFSET = 44L
        const val COLOR_COUNT_OFFSET = 48L
        const val PALETTE_SIZE_OFFSET = 52L
        const val PALETTE_OFFSET = 56L
        const val PALETTE_COLORS = 256
        const val PALETTE_BYTES = 1024L
        const val INDEX_TABLE_OFFSET = 48L
        const val FRAME_HEADER_BYTES = 8L
        const val LEGACY_FRAME_HEADER_BYTES = 12L
        const val MAX_DIMENSION = 8192
        const val MAX_FRAME_PIXELS = 16L * 1024L * 1024L
    }
}
