package com.ybmir2.preview.logic

import java.util.Locale

/** Validates a single SAF child name before resolving it under the selected tree. */
object AssetFileName {
    fun requireSupported(name: String) {
        require(name.isNotBlank()) { "asset file name must not be blank" }
        require(name != "." && name != "..") { "asset file name must be a child document name" }
        require('/' !in name && '\\' !in name) { "asset file name must not contain a path separator" }
        require(name.none { it.isISOControl() }) { "asset file name must not contain control characters" }
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        require(extension == "wil" || extension == "wix") { "only WIL/WIX assets are supported" }
    }
}
