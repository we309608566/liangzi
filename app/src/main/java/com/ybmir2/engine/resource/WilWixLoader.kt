package com.ybmir2.engine.resource

import java.io.File

/** Deliberately reports unsupported until the target legacy record layout is verified. */
class WilWixLoader(private val dataRoot: File = File("/storage/emulated/0/mir2/Data")) {
    fun findLibrary(baseName: String): Pair<File, File>? {
        val wil = File(dataRoot, "$baseName.wil")
        val wix = File(dataRoot, "$baseName.wix")
        return if (wil.isFile && wix.isFile) wil to wix else null
    }

    fun decodeFrame(library: Pair<File, File>, index: Int): Nothing {
        require(index >= 0) { "Frame index must be non-negative" }
        error("WIL/WIX decoding is disabled in the clean baseline pending real 10th-anniversary sample validation")
    }
}
