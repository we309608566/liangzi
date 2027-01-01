package com.mir2.preview

import android.graphics.Bitmap
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * WIL/WIX reader following the #ILIB/#INDX layouts used by the anniversary client
 * and cross-checked against pyq0109/mirgo's independent reader.
 */
class WilLibrary(
    private val wil: File,
    private val wix: File,
    private val maxDecodedFrameBytes: Long = DEFAULT_MAX_FRAME_BYTES
) : AutoCloseable {
    companion object {
        const val DEFAULT_MAX_FRAME_BYTES = 32L * 1024L * 1024L
    }
    data class FrameInfo(
        val width: Int,
        val height: Int,
        val drawX: Int,
        val drawY: Int,
        val offset: Long
    )

    private val file = RandomAccessFile(wil, "r")
    private val offsets: LongArray
    private val palette: IntArray
    private val colorCount: Int
    private val btVersion: Int

    private fun readIntLE(input: RandomAccessFile): Int {
        val bytes = ByteArray(4)
        input.readFully(bytes)
        return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).int
    }

    init {
        try {
            require(wil.isFile && wix.isFile) { "WIL/WIX file pair not found" }
            require(file.length() >= 1080L) { "WIL file is too small" }
    
            val magic = ByteArray(5)
            file.seek(0L)
            file.readFully(magic)
            val signature = String(magic, Charsets.US_ASCII)
            require(!signature.startsWith("WILI")) {
                "Unsupported WILI signature; only standard WIL/WIX or #ILIB/#INDX are accepted"
            }
            val isILib = signature == "#ILIB"
    
            val wilImageCount: Int
            val paletteOffset: Long
            if (isILib) {
                // #ILIB: version flag, image count, color count, palette size at byte 40.
                file.seek(40L)
                val versionFlag = readIntLE(file)
                wilImageCount = readIntLE(file)
                colorCount = readIntLE(file)
                readIntLE(file) // palette size
                btVersion = if (versionFlag == 0) 0 else 1
                paletteOffset = 56L
            } else {
                // Standard WIL: five-byte magic + 36-byte title + four 32-bit fields.
                file.seek(5L + 36L)
                wilImageCount = readIntLE(file)
                colorCount = readIntLE(file)
                readIntLE(file) // palette size
                val versionFlag = readIntLE(file)
                btVersion = if (versionFlag == 0) 1 else 0
                if (btVersion == 1) file.seek(file.filePointer - 4L)
                paletteOffset = file.filePointer
            }
    
            require(wilImageCount in 1..100_000) {
                "Invalid WIL image count: $wilImageCount"
            }
            require(colorCount in 1..65536) { "Unsupported WIL color count: $colorCount" }
            require(paletteOffset + 1024L <= file.length()) { "Truncated WIL palette" }
    
            file.seek(paletteOffset)
            val rawPalette = ByteArray(1024)
            file.readFully(rawPalette)
            palette = IntArray(256) { i ->
                val p = i * 4
                val b = rawPalette[p].toInt() and 255
                val g = rawPalette[p + 1].toInt() and 255
                val r = rawPalette[p + 2].toInt() and 255
                ((if (i == 0) 0 else 255) shl 24) or (r shl 16) or (g shl 8) or b
            }
    
            RandomAccessFile(wix, "r").use { idx ->
                require(idx.length() >= 48L) { "WIX file is too small" }
                val wixMagic = ByteArray(5)
                idx.readFully(wixMagic)
                val wixSignature = String(wixMagic, Charsets.US_ASCII)
                require(!wixSignature.startsWith("WIXI")) {
                    "Unsupported WIXI signature; only standard WIX or #INDX are accepted"
                }
                val isIIdx = wixSignature == "#INDX"
                if (isIIdx) {
                    idx.seek(44L)
                } else {
                    // Standard WIX: magic + title + count + version flag.
                    idx.seek(5L + 36L)
                }
                val indexCount = readIntLE(idx)
                if (!isIIdx) {
                    readIntLE(idx) // version flag
                    if (btVersion == 1) idx.seek(idx.filePointer - 4L)
                }
                require(indexCount == wilImageCount) {
                    "WIX/WIL image count mismatch: wix=$indexCount wil=$wilImageCount"
                }
                require(idx.filePointer + indexCount.toLong() * 4L <= idx.length()) {
                    "Truncated WIX offset table"
                }
                offsets = LongArray(indexCount) {
                    readIntLE(idx).toLong() and 0xffffffffL
                }
            }
        
        } catch (error: Throwable) {
            try { file.close() } catch (_: Exception) { }
            throw error
        }
    }

    val indexEntryCount: Int get() = offsets.size

    /** True when the WIX slot points at a real image record rather than an empty frame. */
    fun hasImage(index: Int): Boolean = index in offsets.indices && offsets[index] >= 1080L

    private fun rowBytes(width: Int, bytesPerPixel: Int): Int = WilFormat.rowBytes(width, bytesPerPixel)

    fun frameInfo(index: Int): FrameInfo {
        require(index in offsets.indices) { "Image index out of range: $index" }
        val offset = offsets[index]
        val recordHeaderSize = if (btVersion == 0) 12L else 8L
        val recordEnd = WilFormat.nextRecordEnd(offsets, index, file.length())
            ?: error("Invalid WIL record boundary for image $index: offset=$offset")
        require(offset + recordHeaderSize <= recordEnd) {
            "Invalid WIL record boundary for image $index: offset=$offset end=$recordEnd"
        }

        file.seek(offset)
        val header = ByteArray(8)
        file.readFully(header)
        val b = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val width = b.short.toInt()
        val height = b.short.toInt()
        val x = b.short.toInt()
        val y = b.short.toInt()
        require(width in 1..4096 && height in 1..4096) {
            "Invalid dimensions at image $index: ${width}x${height}"
        }

        val bytesPerPixel = if (colorCount > 256) 2 else 1
        val pixelOffset = offset + recordHeaderSize
        val pixelLength = rowBytes(width, bytesPerPixel).toLong() * height
        require(WilFormat.payloadFits(pixelOffset, pixelLength, recordEnd)) {
            "Truncated image $index: payloadEnd=${pixelOffset + pixelLength} recordEnd=$recordEnd"
        }
        return FrameInfo(width, height, x, y, offset)
    }

    @Synchronized
    fun decode(index: Int): Pair<Bitmap, FrameInfo> {
        val info = frameInfo(index)
        val decodedBytes = info.width.toLong() * info.height.toLong() * 4L
        require(decodedBytes <= maxDecodedFrameBytes) {
            "Decoded frame exceeds memory limit: ${decodedBytes} bytes > ${maxDecodedFrameBytes} bytes"
        }
        val bytesPerPixel = if (colorCount > 256) 2 else 1
        val stride = rowBytes(info.width, bytesPerPixel)
        val headerBytes = if (btVersion == 0) 12L else 8L
        file.seek(info.offset + headerBytes)
        val rawRow = ByteArray(stride)

        // Stream one source row at a time; no full-image raw or IntArray allocation.
        val rowColors = IntArray(info.width)
        val bitmap = Bitmap.createBitmap(info.width, info.height, Bitmap.Config.ARGB_8888)
        try {
            for (y in 0 until info.height) {
                file.readFully(rawRow)
                for (x in 0 until info.width) {
                    rowColors[x] = if (bytesPerPixel == 1) {
                        palette[rawRow[x].toInt() and 255]
                    } else {
                        val lo = rawRow[x * 2].toInt() and 255
                        val hi = rawRow[x * 2 + 1].toInt() and 255
                        val value = lo or (hi shl 8)
                        if (value == 0) 0 else {
                            val r5 = (value ushr 11) and 0x1f
                            val g6 = (value ushr 5) and 0x3f
                            val b5 = value and 0x1f
                            val r8 = (r5 shl 3) or (r5 ushr 2)
                            val g8 = (g6 shl 2) or (g6 ushr 4)
                            val b8 = (b5 shl 3) or (b5 ushr 2)
                            (255 shl 24) or (r8 shl 16) or (g8 shl 8) or b8
                        }
                    }
                }
                bitmap.setPixels(rowColors, 0, info.width, 0, info.height - 1 - y, info.width, 1)
            }
            return bitmap to info
        } catch (error: Throwable) {
            bitmap.recycle()
            throw error
        }
    }

    override fun close() = file.close()
}
