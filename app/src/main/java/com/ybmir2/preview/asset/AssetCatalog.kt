package com.ybmir2.preview.asset

import java.io.File
import java.io.FileInputStream

class AssetCatalog(private val root: File = File("/storage/emulated/0/mir2/Data")) {
    data class LibraryPair(val name: String, val wil: File, val wix: File, val format: WilSignature) {
        override fun toString() = "$name (${if (format == WilSignature.WILI_UNSUPPORTED) "WILI 不支持" else "WIL/WIX"})"
    }
    enum class WilSignature { STANDARD_OR_UNKNOWN, WILI_UNSUPPORTED }

    fun scan(): List<LibraryPair> {
        if (!root.isDirectory) return emptyList()
        val files = root.listFiles()?.filter { it.isFile } ?: return emptyList()
        return files.groupBy { it.nameWithoutExtension.lowercase() }.mapNotNull { (stem, entries) ->
            val wil = entries.firstOrNull { it.extension.equals("wil", true) }
            val wix = entries.firstOrNull { it.extension.equals("wix", true) }
            if (wil == null || wix == null) null else LibraryPair(stem, wil, wix, detectSignature(wil))
        }.sortedBy { it.name }
    }

    private fun detectSignature(file: File): WilSignature = try {
        val header = ByteArray(4)
        FileInputStream(file).use { input ->
            if (input.read(header) == 4) signatureOf(header) else WilSignature.STANDARD_OR_UNKNOWN
        }
    } catch (_: Exception) { WilSignature.STANDARD_OR_UNKNOWN }

    companion object {
        fun signatureOf(header: ByteArray): WilSignature =
            if (header.size >= 4 && header.copyOfRange(0, 4).contentEquals(byteArrayOf(0x57, 0x49, 0x4c, 0x49)))
                WilSignature.WILI_UNSUPPORTED else WilSignature.STANDARD_OR_UNKNOWN
    }
}
