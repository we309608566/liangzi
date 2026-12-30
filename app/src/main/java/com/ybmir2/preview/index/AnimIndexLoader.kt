package com.ybmir2.preview.index

import java.io.File

/**
 * Legacy CSV animation indexes are intentionally unsupported.
 * Animation definitions are resolved only through AppearanceMapping.
 */
class AnimIndexLoader {
    fun loadAllGroups(baseDir: File): List<AnimGroup> = emptyList()
}
