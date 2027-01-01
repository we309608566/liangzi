package com.mir2.preview

import android.graphics.Bitmap
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * WIL/WIX reader for the #ILIB/#INDX layout in the highest-priority
 * 10th-anniversary Android client port (we309608566/mir2, branch
 * android-client-rebuild, pinned commit 1e306daad5c380ed41c20e3cb40b6f80bf9091c).
 * The port's original decoder uses DWORD-aligned rows. The retained real Hum
 * smoke frame is 60 pixels wide, so it cannot distinguish packed from aligned
 * 8-bit rows; physical WIX boundaries select only a payload size that fits the
 * current record, without reading into the next record. No packed-row claim is
 * made for unaligned real frames until such a source sample is verified.
 */
class WilLibrary(
    private val wil: File,
    private val wix: File,
    private val maxDecodedFrameBytes: Long = DEFAULT_MAX_FRAME_BYTES,
    private val externalPaletteFile: File? = null
) : AutoCloseable {
    companion object {
        const val DEFAULT_MAX_FRAME_BYTES = 32L * 1024L * 1024L
    }
    data class FrameInfo(
        val width: Int,
        val height: Int,
        val drawX: Int,
        val drawY: Int,
        val offset: Long,
        val rowStrideBytes: Int,
        val bytesPerPixel: Int
    )

    private val file = RandomAccessFile(wil, "r")
    private val offsets: LongArray
    private var dataStart: Long = 1080L
    private val sortedRecordOffsets: LongArray
    private val palette: IntArray
    private val colorCount: Int
    private val btVersion: Int

    private fun findSiblingPalette(): File? {
        val parent = wil.parentFile ?: return null
        val matches = parent.listFiles()?.filter {
            it.isFile &&
                it.nameWithoutExtension.equals(wil.nameWithoutExtension, ignoreCase = true) &&
                it.extension.equals("pal", ignoreCase = true)
        }.orEmpty()
        require(matches.size <= 1) {
            "Ambiguous sibling .PAL files for ${wil.name}: ${matches.joinToString { it.name }}"
        }
        return matches.singleOrNull()
    }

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
            require(signature == "#ILIB" || signature == "WEMA1") {
                "Unsupported WIL signature: $signature; expected #ILIB or WEMA1"
            }
            val isILib = signature == "#ILIB"
    
            val wilImageCount: Int
            val paletteOffset: Long
            val paletteBytes: Int
            if (isILib) {
                // #ILIB: version flag, image count, color count, palette size at byte 40.
                file.seek(40L)
                val versionFlag = readIntLE(file)
                wilImageCount = readIntLE(file)
                colorCount = readIntLE(file)
                paletteBytes = readIntLE(file)
                btVersion = if (versionFlag == 0) 0 else 1
                paletteOffset = 56L
            } else {
                // Standard WIL: five-byte magic + 36-byte title + four 32-bit fields.
                file.seek(5L + 36L)
                wilImageCount = readIntLE(file)
                colorCount = readIntLE(file)
                paletteBytes = readIntLE(file)
                val versionFlag = readIntLE(file)
                btVersion = if (versionFlag == 0) 1 else 0
                if (btVersion == 1) file.seek(file.filePointer - 4L)
                paletteOffset = file.filePointer
            }
    
            require(wilImageCount in 1..100_000) {
                "Invalid WIL image count: $wilImageCount"
            }
            require(colorCount == 256 || colorCount == 65536) { "Unsupported WIL color count: $colorCount; only indexed-8 and RGB565-16 are validated" }
            dataStart = maxOf(1080L, paletteOffset + maxOf(paletteBytes, 1024).toLong())
            require(dataStart <= file.length()) { "WIL palette/header area is truncated" }

            palette = if (colorCount == 256) {
                val embeddedAvailable = paletteBytes in setOf(768, 1024) &&
                    paletteOffset + paletteBytes.toLong() <= file.length()
                if (embeddedAvailable) {
                    file.seek(paletteOffset)
                    val rawPalette = ByteArray(paletteBytes)
                    file.readFully(rawPalette)
                    WilPalette.decode(rawPalette)
                } else {
                    val palFile = externalPaletteFile?.takeIf { it.isFile } ?: findSiblingPalette()
                    require(palFile != null && palFile.isFile) {
                        "8-bit WIL has no valid embedded palette; expected sibling .PAL with 768 RGB or 1024 RGBQUAD bytes"
                    }
                    WilPalette.decode(palFile.readBytes())
                }
            } else {
                IntArray(256)
            }
    
            RandomAccessFile(wix, "r").use { idx ->
                require(idx.length() >= 48L) { "WIX file is too small" }
                val wixMagic = ByteArray(5)
                idx.readFully(wixMagic)
                val wixSignature = String(wixMagic, Charsets.US_ASCII)
                require(!wixSignature.startsWith("WIXI")) {
                    "Unsupported WIXI signature; only standard WIX or #INDX are accepted"
                }
                require(wixSignature == "#INDX" || wixSignature == "WEMA1") {
                    "Unsupported WIX signature: $wixSignature; expected #INDX or WEMA1"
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
                sortedRecordOffsets = WilFormat.sortedRecordOffsets(offsets, dataStart)
            }
        
        } catch (error: Throwable) {
            try { file.close() } catch (_: Exception) { }
            throw error
        }
    }

    val indexEntryCount: Int get() = offsets.size

    /** True when the WIX slot points at a real image record rather than an empty frame. */
    internal fun paletteColor(index: Int): Int = palette.getOrElse(index) { 0 }

    fun hasImage(index: Int): Boolean {
        if (index !in offsets.indices) return false
        val offset = offsets[index]
        val recordHeaderSize = if (btVersion == 0) 12L else 8L
        // Empty, out-of-file and truncated-record offsets are not image slots.
        return offset >= dataStart && offset <= file.length() - recordHeaderSize
    }

    private fun rowBytes(width: Int, bytesPerPixel: Int): Int = WilFormat.rowBytes(width, bytesPerPixel)

    /** Validates record header, dimensions, physical boundary and complete pixel payload without allocating a Bitmap. */
    fun hasValidFrame(index: Int): Boolean = try {
        frameInfo(index)
        true
    } catch (_: Exception) {
        false
    }

    fun frameInfo(index: Int): FrameInfo {
        require(index in offsets.indices) { "Image index out of range: $index" }
        val offset = offsets[index]
        val recordHeaderSize = if (btVersion == 0) 12L else 8L
        val recordEnd = WilFormat.nextRecordEnd(sortedRecordOffsets, offset, file.length())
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
        val availablePixelBytes = recordEnd - pixelOffset
        val stride = WilFormat.resolveRowBytes(width, height, bytesPerPixel, availablePixelBytes)
        val pixelLength = stride.toLong() * height
        require(WilFormat.payloadFits(pixelOffset, pixelLength, recordEnd)) {
            "Truncated image $index: payloadEnd=${pixelOffset + pixelLength} recordEnd=$recordEnd"
        }
        return FrameInfo(width, height, x, y, offset, stride, bytesPerPixel)
    }

    private fun pixelColor(rawRow: ByteArray, x: Int, bytesPerPixel: Int): Int =
        if (bytesPerPixel == 1) {
            palette[rawRow[x].toInt() and 255]
        } else {
            val lo = rawRow[x * 2].toInt() and 255
            val hi = rawRow[x * 2 + 1].toInt() and 255
            WilFormat.rgb565ToArgb(lo or (hi shl 8))
        }

    /** Reads one decoded output pixel; shares the exact palette/RGB565 conversion used by decode(). */
    @Synchronized
    internal fun pixelArgbAt(index: Int, x: Int, y: Int): Int {
        val info = frameInfo(index)
        require(x in 0 until info.width && y in 0 until info.height) {
            "Pixel coordinate outside frame: ($x,$y) in ${info.width}x${info.height}"
        }
        val headerBytes = if (btVersion == 0) 12L else 8L
        val sourceY = info.height - 1 - y
        val rowOffset = info.offset + headerBytes + sourceY.toLong() * info.rowStrideBytes
        file.seek(rowOffset)
        val rawRow = ByteArray(info.rowStrideBytes)
        file.readFully(rawRow)
        return pixelColor(rawRow, x, info.bytesPerPixel)
    }

    @Synchronized
    fun decode(index: Int): Pair<Bitmap, FrameInfo> {
        val info = frameInfo(index)
        val decodedBytes = info.width.toLong() * info.height.toLong() * 4L
        require(decodedBytes <= maxDecodedFrameBytes) {
            "Decoded frame exceeds memory limit: ${decodedBytes} bytes > ${maxDecodedFrameBytes} bytes"
        }
        val bytesPerPixel = info.bytesPerPixel
        val stride = info.rowStrideBytes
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
                    rowColors[x] = pixelColor(rawRow, x, bytesPerPixel)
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
