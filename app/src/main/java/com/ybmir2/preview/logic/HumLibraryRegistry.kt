package com.ybmir2.preview.logic

import com.ybmir2.preview.jni.NativeSpriteBridge

/**
 * Resolves Delphi shared Hum/effect libraries from the canonical Data directory.
 * Optional libraries are independent: a missing Magic library never disables
 * the mandatory Hum body preview.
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
        val magicImageCount: Int = 0,
        val magic2ImageCount: Int = 0,
        val humWingImageCount: Int = 0,
        val effectImageCount: Int = 0,
        val error: String? = null
    )

    data class Binding(val key: String, val nativeId: Int, val library: WilLibrary)

    // IDs 1..7 are the pinned Delphi shared Data libraries. External equipment
    // uses disjoint 10,000+ and 20,000+ ranges.
    private val ids = linkedMapOf(
        "WHumImg" to 1,
        "WHairImg" to 2,
        "WWeapon" to 3,
        "WMagicImages" to 4,
        "WMagic2Images" to 5,
        "WHumWingImages" to 6,
        "WEffectImg" to 7,
        "WMon21Img" to 8,
        "WMon22Img" to 9,
        "WDragonImg" to 10
    )
    private val externalHumBaseId = 10_000
    private val externalWeaponBaseId = 20_000
    @Volatile private var openedPaths: Map<Int, String> = emptyMap()
    @Volatile private var openedMagicImageCounts: Map<Int, Int> = emptyMap()
    private val externalOpenedPaths = linkedMapOf<Int, String>()

    internal fun isUsableMagicImageCount(imageCount: Int): Boolean = imageCount > 0

    internal fun isMagicFrameIndexInRange(frameIndex: Int, imageCount: Int): Boolean =
        frameIndex >= 0 && imageCount > 0 && frameIndex < imageCount

    /** Return a user-facing reason when a requested sprite index cannot exist in its library. */
    @Synchronized
    fun magicFrameIssue(assetKey: String, frameIndex: Int): String? {
        val registryKey = when (assetKey) {
            "Magic" -> "WMagicImages"
            "Magic2" -> "WMagic2Images"
            else -> return "不支持的 Magic 图库标识：" + assetKey
        }
        val nativeId = ids.getValue(registryKey)
        val imageCount = openedMagicImageCounts[nativeId] ?: 0
        if (!openedPaths.containsKey(nativeId) || !isUsableMagicImageCount(imageCount)) {
            return "技能图库未就绪：" + assetKey
        }
        if (!isMagicFrameIndexInRange(frameIndex, imageCount)) {
            return "技能帧越界：" + assetKey + " 帧 " + frameIndex +
                "，图库有效范围 0.." + (imageCount - 1) + "（共 " + imageCount + " 帧）"
        }
        return null
    }

    @Synchronized
    private fun refreshMagicImageCounts(bindings: List<Binding>) {
        openedMagicImageCounts = bindings.mapNotNull { binding ->
            val id = binding.nativeId
            if (openedPaths[id] != binding.library.wil.absolutePath) return@mapNotNull null
            id to NativeSpriteBridge.nativeLibraryImageCount(id)
        }.toMap()
    }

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

    /** Explain whether the requested Magic WIL/WIX pair is open before playback starts. */
    @Synchronized
    fun magicAssetStatus(assetKey: String): String {
        val registryKey = when (assetKey) {
            "Magic" -> "WMagicImages"
            "Magic2" -> "WMagic2Images"
            else -> return "不支持的 Magic 图库标识：$assetKey"
        }
        val nativeId = ids.getValue(registryKey)
        if (openedPaths.containsKey(nativeId)) {
            val imageCount = openedMagicImageCounts[nativeId] ?: 0
            return if (isUsableMagicImageCount(imageCount)) "可用"
            else "图库已打开但没有可读取的帧（imageCount=$imageCount）"
        }
        val fileName = if (assetKey == "Magic") "Magic.wil + Magic.wix" else "Magic2.wil + Magic2.wix"
        return "缺少或尚未打开 Data/$fileName"
    }

    /** Resolve the public MagicDef asset key only when that exact WIL is open. */
    @Synchronized
    fun resolveMagicAssetKey(assetKey: String): Int? {
        val registryKey = when (assetKey) {
            "Magic" -> "WMagicImages"
            "Magic2" -> "WMagic2Images"
            else -> return null
        }
        val nativeId = ids.getValue(registryKey)
        return nativeId.takeIf {
            openedPaths.containsKey(it) &&
                isUsableMagicImageCount(openedMagicImageCounts[it] ?: 0)
        }
    }

    /** Resolve Magic libraries independently from the optional Hum actor base. */
    fun resolveMagicLibraries(libraries: List<WilLibrary>): List<Binding> {
        fun uniqueDataLibrary(name: String): WilLibrary? {
            val candidates = libraries.filter {
                it.name.equals(name, ignoreCase = true) &&
                    it.wil.parentFile?.name.equals("Data", ignoreCase = true)
            }
            return candidates.singleOrNull()
        }
        return buildList {
            uniqueDataLibrary("Magic")?.let {
                add(Binding("WMagicImages", ids.getValue("WMagicImages"), it))
            }
            uniqueDataLibrary("Magic2")?.let {
                add(Binding("WMagic2Images", ids.getValue("WMagic2Images"), it))
            }
        }
    }

    fun resolve(libraries: List<WilLibrary>): List<Binding>? {
        fun uniqueDataLibrary(name: String): WilLibrary? {
            val candidates = libraries.filter {
                it.name.equals(name, ignoreCase = true) &&
                    it.wil.parentFile?.name.equals("Data", ignoreCase = true)
            }
            return candidates.singleOrNull()
        }
        val body = uniqueDataLibrary("Hum") ?: return null
        val bindings = mutableListOf(Binding("WHumImg", ids.getValue("WHumImg"), body))
        uniqueDataLibrary("Hair")?.let { bindings += Binding("WHairImg", ids.getValue("WHairImg"), it) }
        uniqueDataLibrary("Weapon")?.let { bindings += Binding("WWeapon", ids.getValue("WWeapon"), it) }
        uniqueDataLibrary("Magic")?.let { bindings += Binding("WMagicImages", ids.getValue("WMagicImages"), it) }
        uniqueDataLibrary("Magic2")?.let { bindings += Binding("WMagic2Images", ids.getValue("WMagic2Images"), it) }
        uniqueDataLibrary("HumEffect")?.let { bindings += Binding("WHumWingImages", ids.getValue("WHumWingImages"), it) }
        uniqueDataLibrary("Effect")?.let { bindings += Binding("WEffectImg", ids.getValue("WEffectImg"), it) }
        uniqueDataLibrary("Mon21")?.let { bindings += Binding("WMon21Img", ids.getValue("WMon21Img"), it) }
        uniqueDataLibrary("Mon22")?.let { bindings += Binding("WMon22Img", ids.getValue("WMon22Img"), it) }
        uniqueDataLibrary("Dragon")?.let { bindings += Binding("WDragonImg", ids.getValue("WDragonImg"), it) }
        return bindings
    }

    @Synchronized
    fun ensureOpen(libraries: List<WilLibrary>): Resolution {
        // Magic preview is an independent scene feature: open these two libraries
        // even when the optional Hum actor base library is not present.
        val magicBindings = resolveMagicLibraries(libraries)
        for (binding in magicBindings) {
            val path = binding.library.wil.absolutePath
            val existingPath = openedPaths[binding.nativeId]
            if (existingPath == null) {
                if (NativeSpriteBridge.nativeOpenLibrary(
                        binding.nativeId, path, binding.library.wix.absolutePath
                    )
                ) {
                    openedPaths = openedPaths + (binding.nativeId to path)
                }
            }
        }

        val bindings = resolve(libraries) ?: run {
            refreshMagicImageCounts(magicBindings)
            val activeMagic = magicBindings.filter {
                openedPaths[it.nativeId] == it.library.wil.absolutePath
            }.associate { it.key to it.nativeId }
            fun count(key: String): Int =
                activeMagic[key]?.let { NativeSpriteBridge.nativeLibraryImageCount(it) } ?: 0
            return Resolution(
                ready = false,
                libraryIds = activeMagic,
                hairImageCount = 0,
                bodyLibraryPath = null,
                magicImageCount = count("WMagicImages"),
                magic2ImageCount = count("WMagic2Images"),
                error = "缺少唯一的 Data/Hum.wil + Data/Hum.wix；Magic 图库仍可独立使用"
            )
        }
        val bodyBinding = bindings.first { it.key == "WHumImg" }
        val desiredBodyPath = bodyBinding.library.wil.absolutePath
        val existingBodyPath = openedPaths[bodyBinding.nativeId]
        if (existingBodyPath != null && existingBodyPath != desiredBodyPath) {
            return Resolution(
                ready = false, libraryIds = emptyMap(), hairImageCount = 0,
                bodyLibraryPath = null,
                error = "Hum 原生图库已绑定到另一条 Data 路径；为避免错误复用 native ID，本次不切换"
            )
        }

        for (binding in bindings) {
            val path = binding.library.wil.absolutePath
            val existingPath = openedPaths[binding.nativeId]
            if (existingPath != null) {
                if (existingPath != path && binding.key == "WHumImg") {
                    return Resolution(false, emptyMap(), 0, null,
                        error = "Hum 原生图库路径冲突，拒绝复用 native ID")
                }
                continue
            }
            val ok = NativeSpriteBridge.nativeOpenLibrary(
                binding.nativeId, path, binding.library.wix.absolutePath
            )
            if (ok) {
                openedPaths = openedPaths + (binding.nativeId to path)
            } else if (binding.key == "WHumImg") {
                return Resolution(
                    ready = false, libraryIds = emptyMap(), hairImageCount = 0,
                    bodyLibraryPath = null,
                    error = "打开 Data/Hum.wil 失败（native parser rejected this WIL/WIX pair）"
                )
            }
            // Hair, Weapon, Magic and Magic2 are optional. A missing or invalid
            // optional pair disables only that component/effect.
        }

        refreshMagicImageCounts(magicBindings)
        val activeIds = bindings.filter {
            openedPaths[it.nativeId] == it.library.wil.absolutePath
        }.associate { it.key to it.nativeId }
        fun imageCount(key: String): Int =
            activeIds[key]?.let { NativeSpriteBridge.nativeLibraryImageCount(it) } ?: 0

        return Resolution(
            ready = "WHumImg" in activeIds,
            libraryIds = activeIds,
            hairImageCount = imageCount("WHairImg"),
            bodyLibraryPath = desiredBodyPath,
            bodyImageCount = imageCount("WHumImg"),
            weaponImageCount = imageCount("WWeapon"),
            magicImageCount = imageCount("WMagicImages"),
            magic2ImageCount = imageCount("WMagic2Images"),
            humWingImageCount = imageCount("WHumWingImages"),
            effectImageCount = imageCount("WEffectImg"),
            error = null
        )
    }
}
