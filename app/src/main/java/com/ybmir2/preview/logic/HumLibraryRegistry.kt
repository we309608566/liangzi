package com.ybmir2.preview.logic

import com.ybmir2.preview.jni.NativeSpriteBridge

/**
 * Resolves the three shared Hum component libraries named by Delphi Share.pas.
 * A binding is accepted only from the canonical Data directory (case-insensitive
 * for Android copies); ambiguous duplicate files are rejected rather than guessed.
 */
object HumLibraryRegistry {
    const val HUMAN_FRAME = 600

    data class Resolution(
        val ready: Boolean,
        val libraryIds: Map<String, Int>,
        val hairImageCount: Int,
        val bodyLibraryPath: String?,
        val bodyImageCount: Int = 0,
        val weaponImageCount: Int = 0,
        val error: String? = null
    )

    data class Binding(val key: String, val nativeId: Int, val library: WilLibrary)

    private val ids = linkedMapOf("WHumImg" to 1, "WHairImg" to 2, "WWeapon" to 3)
    private val externalHumBaseId = 10_000
    private val externalWeaponBaseId = 20_000
    @Volatile private var openedPaths: Map<Int, String> = emptyMap()
    private val externalOpenedPaths = linkedMapOf<Int, String>()

    fun externalFileIndex(library: WilLibrary, folder: String): Int? {
        if (!library.wil.parentFile?.name.equals(folder, ignoreCase = true) ||
            !library.wil.parentFile?.parentFile?.name.equals("Graphics", ignoreCase = true)) return null
        return library.name.toIntOrNull()
    }

    fun resolveExternal(libraries: List<WilLibrary>, key: String): Binding? {
        val match = Regex("^(HumExternal|WeaponExternal):(\\d+)$").matchEntire(key) ?: return null
        val kind = match.groupValues[1]
        val fileIndex = match.groupValues[2].toIntOrNull() ?: return null
        val folder = if (kind == "HumExternal") "Human" else "Weapon"
        val minimum = if (kind == "HumExternal") 50 else 100
        if (fileIndex < minimum) return null
        val candidates = libraries.filter { library ->
            library.name == fileIndex.toString() &&
                library.wil.parentFile?.name.equals(folder, ignoreCase = true) &&
                library.wil.parentFile?.parentFile?.name.equals("Graphics", ignoreCase = true)
        }
        val library = candidates.singleOrNull() ?: return null
        val nativeId = (if (kind == "HumExternal") externalHumBaseId else externalWeaponBaseId) + fileIndex
        return Binding(key, nativeId, library)
    }

    @Synchronized
    fun ensureExternalOpen(libraries: List<WilLibrary>, keys: Set<String>): Map<String, Int> {
        val result = linkedMapOf<String, Int>()
        for (key in keys.sorted()) {
            val binding = resolveExternal(libraries, key) ?: continue
            val path = binding.library.wil.absolutePath
            val existing = externalOpenedPaths[binding.nativeId]
            if (existing != null) {
                if (existing == path) result[key] = binding.nativeId
                continue
            }
            val opened = NativeSpriteBridge.nativeOpenLibrary(
                binding.nativeId, path, binding.library.wix.absolutePath
            )
            if (opened) {
                externalOpenedPaths[binding.nativeId] = path
                result[key] = binding.nativeId
            }
        }
        return result
    }

    fun resolve(libraries: List<WilLibrary>): List<Binding>? {
        val bindings = mutableListOf<Binding>()
        for ((key, id) in ids) {
            val fileName = when (key) {
                "WHumImg" -> "Hum"
                "WHairImg" -> "Hair"
                else -> "Weapon"
            }
            val candidates = libraries.filter {
                it.name.equals(fileName, ignoreCase = true) &&
                    it.wil.parentFile?.name.equals("Data", ignoreCase = true)
            }
            val selected = candidates.singleOrNull() ?: return null
            bindings += Binding(key, id, selected)
        }
        return bindings
    }

    @Synchronized
    fun ensureOpen(libraries: List<WilLibrary>): Resolution {
        val bindings = resolve(libraries) ?: return Resolution(
            ready = false, libraryIds = emptyMap(), hairImageCount = 0,
            bodyLibraryPath = null,
            error = "Data/Hum.wil、Data/Hair.wil、Data/Weapon.wil 必须各有且仅有一组 WIL/WIX"
        )
        val desired = bindings.associate { it.nativeId to it.library.wil.absolutePath }
        if (openedPaths.isNotEmpty() && openedPaths != desired) {
            return Resolution(
                ready = false, libraryIds = emptyMap(), hairImageCount = 0,
                bodyLibraryPath = null,
                error = "原生图库已用另一组 Data 路径初始化；为避免错误复用 native ID，本次不切换"
            )
        }
        if (openedPaths.isEmpty()) {
            val opened = mutableListOf<Int>()
            for (binding in bindings) {
                val ok = NativeSpriteBridge.nativeOpenLibrary(
                    binding.nativeId,
                    binding.library.wil.absolutePath,
                    binding.library.wix.absolutePath
                )
                if (!ok) {
                    opened.asReversed().forEach { libraryId -> NativeSpriteBridge.nativeCloseLibrary(libraryId) }
                    return Resolution(
                        ready = false, libraryIds = emptyMap(), hairImageCount = 0,
                        bodyLibraryPath = null,
                        error = "打开 ${binding.library.name}.wil 失败（native parser rejected this WIL/WIX pair）"
                    )
                }
                opened += binding.nativeId
            }
            openedPaths = desired
        }
        return Resolution(
            ready = true,
            libraryIds = ids.toMap(),
            hairImageCount = NativeSpriteBridge.nativeLibraryImageCount(ids.getValue("WHairImg")),
            bodyLibraryPath = desired.getValue(ids.getValue("WHumImg")),
            bodyImageCount = NativeSpriteBridge.nativeLibraryImageCount(ids.getValue("WHumImg")),
            weaponImageCount = NativeSpriteBridge.nativeLibraryImageCount(ids.getValue("WWeapon"))
        )
    }
}
