package com.mir2.preview

import java.io.File

/**
 * Resolves original relative asset paths on Android's case-sensitive filesystem.
 * The original client path spelling is retained, while directory/file casing on
 * disk may vary between extracted client packages.
 */
object AssetPathResolver {
    fun resolveWilWix(root: File, relativeWilPath: String): Pair<File, File>? {
        if (relativeWilPath.isBlank() || relativeWilPath.startsWith('/') ||
            relativeWilPath.startsWith('\\') || relativeWilPath.split('/', '\\').any {
                it.isBlank() || it == "." || it == ".."
            }) return null

        var current = root
        for (part in relativeWilPath.split('/', '\\')) {
            current = findChild(current, part) ?: return null
        }
        if (!current.isFile || !current.extension.equals("wil", true)) return null

        val wixCandidates = current.parentFile?.listFiles()?.filter {
            it.isFile && it.nameWithoutExtension.equals(current.nameWithoutExtension, true) &&
                it.extension.equals("wix", true)
        }.orEmpty()
        val wix = wixCandidates.singleOrNull() ?: return null
        return current to wix
    }

    private fun findChild(parent: File, name: String): File? {
        val exact = File(parent, name)
        if (exact.exists()) return exact
        val matches = parent.listFiles()?.filter { it.name.equals(name, ignoreCase = true) }.orEmpty()
        return matches.singleOrNull()
    }
}
