package com.mir2.preview

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** Paradox 4+ stores dosGlobalCodePage at byte 0x6A. */
internal object ParadoxCodePage {
    data class Encoding(val codePage: Int, val charset: Charset)

    private val legacyReaderCharset = Charset.forName("IBM-437")

    fun detect(file: File): Encoding {
        RandomAccessFile(file, "r").use { input ->
            require(input.length() > 0x6bL) { "Paradox header is truncated before the DOS code page" }
            input.seek(0x39L)
            val versionId = input.readUnsignedByte()
            val codePage = if (versionId >= 0x05) {
                input.seek(0x6aL)
                input.readUnsignedByte() or (input.readUnsignedByte() shl 8)
            } else {
                437
            }
            val charset = when (codePage) {
                437 -> Charset.forName("IBM-437")
                949 -> Charset.forName("MS949")
                else -> throw IllegalArgumentException(
                    "Unsupported Paradox DOS code page $codePage in ${file.name}; refusing to guess text encoding"
                )
            }
            return Encoding(codePage, charset)
        }
    }

    /** Recover raw bytes from paradoxReader's IBM-437 decode, then use the table's header code page. */
    fun decodeLegacyReaderString(value: String, target: Charset): String {
        val encoded = legacyReaderCharset.newEncoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .encode(CharBuffer.wrap(value))
        val raw = ByteArray(encoded.remaining())
        encoded.get(raw)
        var end = raw.size
        while (end > 0 && raw[end - 1] == 0.toByte()) end--
        return target.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(raw, 0, end))
            .toString()
    }
}
