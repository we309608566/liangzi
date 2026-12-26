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
    @Volatile private var openedPaths: Map<Int, String> = emptyMap()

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
