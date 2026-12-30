package com.ybmir2.preview

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.Spinner
import android.widget.LinearLayout
import android.widget.TextView
import com.ybmir2.preview.index.AnimGroup
import com.ybmir2.preview.index.NativeDecoder
import com.ybmir2.preview.index.AnimIndexLoader
import com.ybmir2.preview.index.CatalogItem
import com.ybmir2.preview.index.MdbCatalogReader
import com.ybmir2.preview.index.ProtoAnimResult
import com.ybmir2.preview.index.MagicItem
import com.ybmir2.preview.index.MonsterItem
import com.ybmir2.preview.version.VersionManager
import com.ybmir2.preview.playback.MirActionPlayer
import com.ybmir2.preview.playback.MirActionSpec
import com.ybmir2.preview.playback.WilFrameGroupRepository
import com.ybmir2.preview.renderer.GLRenderSurfaceView
import com.ybmir2.preview.mapping.AppearanceMapping
import java.io.File

class MainActivity : Activity() {
    private val defaultDataRoot = File("/storage/emulated/0/mir2/Data")
    private var activeDataRoot = defaultDataRoot
    private val versionManager = VersionManager()
    private lateinit var appearanceMapping: AppearanceMapping
    private var versions = emptyList<VersionManager.VersionInfo>()
    private var versionPickerInitialized = false
    private var ignoreInitialVersionSelection = true
    private lateinit var versionPicker: Spinner
    private val groups = mutableListOf<AnimGroup>()
    private val catalogItems = mutableListOf<CatalogItem>()
    private val indexLoader = AnimIndexLoader()
    private lateinit var preview: GLRenderSurfaceView
    @Volatile private var activeRepository: WilFrameGroupRepository? = null
    private var activePlayer: MirActionPlayer? = null
    private var activeSpec: MirActionSpec? = null
    private var activeDirection = 0
    private var playbackGeneration = 0
    private lateinit var status: TextView
    private lateinit var listPanel: LinearLayout
    private var selected = -1
    private var speed = 1f
    private var loop = true
    private var mappingLoaded = false
    private var resolved: ProtoAnimResult? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        appearanceMapping = AppearanceMapping(this, versionManager)
        checkPermissionAndLoad()
    }

    override fun onResume() {
        super.onResume()
        if (::preview.isInitialized) preview.onResume()
        if (::status.isInitialized && hasStorageAccess() && !mappingLoaded) loadIndex()
    }

    override fun onPause() {
        if (::preview.isInitialized) preview.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        playbackGeneration++
        preview.unbindAnimation()
        activeRepository?.close()
        activeRepository = null
        preview.releaseRendererTextures()
        super.onDestroy()
    }

    private fun hasStorageAccess(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    private fun checkPermissionAndLoad() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !hasStorageAccess()) {
            status.text = "请授予“所有文件访问权限”，返回应用后自动扫描素材。"
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = android.net.Uri.parse("package:$packageName")
            })
        } else loadIndex()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 12, 12, 12)
            setBackgroundColor(Color.rgb(22, 24, 29))
        }
        preview = GLRenderSurfaceView(this)
        root.addView(preview, LinearLayout.LayoutParams(-1, 0, 3f))
        status = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            text = "正在初始化"
            setPadding(4, 8, 4, 8)
        }
        root.addView(status)
        versionPicker = Spinner(this)
        root.addView(versionPicker, LinearLayout.LayoutParams(-1, -2))
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER }
        fun button(label: String, action: () -> Unit) {
            controls.addView(Button(this@MainActivity).apply {
                text = label
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        button("上一个") { select(selected - 1) }
        button("播放/暂停") { activePlayer?.let { it.playing = !it.playing }; updateStatus() }
        button("循环") {
            loop = !loop
            if (catalogItems.getOrNull(selected) is CatalogItem.Magic) {
                resolved?.let(::startResolvedPreview)
            } else {
                groups.getOrNull(selected)?.let { startConfiguredGroupPreview(it, false) }
            }
            updateStatus()
        }
        button("倍速") { speed = if (speed >= 2f) 0.5f else speed + 0.5f; activePlayer?.speed = speed; updateStatus() }
        button("方向") { cycleDirection() }
        button("下一个") { select(selected + 1) }
        root.addView(controls)
        listPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = android.widget.ScrollView(this).apply { addView(listPanel) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 2f))
        setContentView(root)
    }

    private fun loadIndex() {
        loadVersionOptions()
        if (!activeDataRoot.isDirectory) {
            status.text = "未找到素材目录：${activeDataRoot.path}"
            return
        }
        val scanned = activeDataRoot.listFiles()?.filter {
            it.isFile && it.extension.equals("wil", true)
        }.orEmpty()
        val paired = scanned.count {
            File(it.parentFile, it.nameWithoutExtension + ".wix").isFile ||
                File(it.parentFile, it.nameWithoutExtension + ".WIX").isFile
        }

        mappingLoaded = indexLoader.loadMapping(activeDataRoot.path)
        groups.clear()
        groups += indexLoader.loadAllGroups(activeDataRoot)
        catalogItems.clear()
        try {
            val database = MdbCatalogReader().loadFile(ensureBundledDatabase())
            catalogItems += database.magic.map { CatalogItem.Magic(it) }
            catalogItems += database.monsters.map { CatalogItem.Monster(it) }
        } catch (error: Exception) {
            status.text = "MDB读取失败：${error.message ?: error.javaClass.simpleName}；仅显示本地帧组配置。"
        }

        listPanel.removeAllViews()
        if (catalogItems.isNotEmpty()) {
            catalogItems.forEachIndexed { index, item ->
                val detail = when (item) {
                    is CatalogItem.Magic -> "技能 · MagID=${item.item.magId} · Effect=${item.item.effect}"
                    is CatalogItem.Monster -> "怪物 · Appr=${item.item.appr}"
                }
                addListRow("${item.displayName}  [$detail]") { select(index) }
            }
        } else {
            groups.forEachIndexed { index, group ->
                addListRow("${group.name}  [${group.type}]  ${group.comment}") { select(index) }
            }
        }

        val source = if (catalogItems.isNotEmpty()) "Database.mdb：技能 ${catalogItems.count { it is CatalogItem.Magic }} 条，怪物 ${catalogItems.count { it is CatalogItem.Monster }} 条"
            else "数据库不可用，帧组配置 ${groups.size} 组"
        status.text = "$source；扫描到 ${scanned.size} 个 WIL（配对 WIX：${paired}）；映射表：${if (mappingLoaded) "已加载" else "缺失/未加载"}。真实 WIL/WIX 帧解码尚未接入。"
        if (catalogItems.isNotEmpty() || groups.isNotEmpty()) select(0)
    }


    /**
     * Materialize the read-only reference database from APK assets into app-private storage.
     * The original client Data directory is never modified and no external MDB is required.
     */
    private fun ensureBundledDatabase(): File {
        val target = File(filesDir, "reference/Database.mdb")
        val expectedLength = assets.openFd("database/Database.mdb").use { it.length }
        if (target.isFile && target.length() == expectedLength) return target

        target.parentFile?.mkdirs()
        val temporary = File(target.parentFile, "Database.mdb.tmp")
        assets.open("database/Database.mdb").use { input ->
            temporary.outputStream().use { output -> input.copyTo(output) }
        }
        check(temporary.length() == expectedLength) {
            "内置 Database.mdb 复制不完整：${temporary.length()}/${expectedLength}"
        }
        if (target.exists() && !target.delete()) {
            temporary.delete()
            error("无法替换应用私有目录中的 Database.mdb")
        }
        check(temporary.renameTo(target)) {
            temporary.delete()
            "无法安装内置 Database.mdb"
        }
        return target
    }

    private fun loadVersionOptions() {
        if (versionPickerInitialized) return
        versions = versionManager.scanVersionList()
        val labels = listOf("公共素材 / 默认版本") + versions.map { it.name }
        versionPicker.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        versionPicker.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (ignoreInitialVersionSelection) {
                    ignoreInitialVersionSelection = false
                    return
                }
                if (position == 0) {
                    val hadVersion = versionManager.selectedVersion != null
                    versionManager.clearSelection()
                    activeDataRoot = defaultDataRoot
                    if (hadVersion) loadIndex()
                } else {
                    loadVersion(versions[position - 1])
                }
            }
        }
        versionPickerInitialized = true
    }

    private fun loadVersion(info: VersionManager.VersionInfo) {
        status.text = "正在只读加载版本 ${info.name} 的 Monster.DB / Magic.DB…"
        Thread {
            val result = runCatching { versionManager.loadVersion(info) }
            runOnUiThread {
                result.onFailure { error ->
                    status.text = "版本 ${info.name} 加载失败：${error.message ?: error.javaClass.simpleName}"
                }.onSuccess { loaded ->
                    val versionData = File(loaded.clientRoot, "Data")
                    activeDataRoot = when {
                        versionData.isDirectory -> versionData
                        loaded.clientRoot.isDirectory -> loaded.clientRoot
                        else -> defaultDataRoot
                    }
                    mappingLoaded = indexLoader.loadMapping(activeDataRoot.path)
                    groups.clear()
                    groups += indexLoader.loadAllGroups(activeDataRoot)
                    catalogItems.clear()
                    catalogItems += loaded.magic.map { row ->
                        CatalogItem.Magic(
                            MagicItem(
                                magId = row.intField("MagID", "MagId") ?: row.id,
                                name = row.name,
                                effectType = row.intField("EffectType") ?: 0,
                                effect = row.id
                            )
                        )
                    }
                    catalogItems += loaded.monsters.map { row ->
                        CatalogItem.Monster(MonsterItem(row.name, row.id))
                    }
                    listPanel.removeAllViews()
                    catalogItems.forEachIndexed { index, item ->
                        val detail = when (item) {
                            is CatalogItem.Magic -> "技能 · MagID=${item.item.magId} · Effect=${item.item.effect}"
                            is CatalogItem.Monster -> "怪物 · Appr=${item.item.appr}"
                        }
                        addListRow("${item.displayName}  [$detail]") { select(index) }
                    }
                    val warning = loaded.warnings.joinToString("；").let {
                        if (it.isBlank()) "" else "；$it"
                    }
                    status.text = "版本 ${info.name}：只读怪物 ${loaded.monsters.size} 条、技能 ${loaded.magic.size} 条；素材目录 ${activeDataRoot.path}$warning"
                    if (catalogItems.isNotEmpty()) select(0)
                }
            }
        }.start()
    }

    private fun addListRow(label: String, action: () -> Unit) {
        listPanel.addView(TextView(this).apply {
            text = label
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(12, 12, 12, 12)
            setOnClickListener { action() }
        })
    }

    private fun select(index: Int) {
        if (catalogItems.isNotEmpty()) {
            if (index !in catalogItems.indices) return
            selected = index
            val item = catalogItems[index]
            resolved = if (versionManager.selectedVersion != null) {
                when (item) {
                    is CatalogItem.Magic -> appearanceMapping.resolveMagic(item.item.effect)
                    is CatalogItem.Monster -> appearanceMapping.resolveMonster(item.item.appr)
                }
            } else {
                when (item) {
                    is CatalogItem.Magic -> indexLoader.feedMagic(item.item.effect)
                    is CatalogItem.Monster -> indexLoader.feedMonster(item.item.appr)
                }
            }
            val detail = when (item) {
                is CatalogItem.Magic -> "Magic MagID=${item.item.magId}, EffectType=${item.item.effectType}, Effect=${item.item.effect}"
                is CatalogItem.Monster -> "Monster Appr=${item.item.appr}"
            }
            val result = resolved
            when {
                result == null -> {
                    status.text = "${item.displayName}（${detail}）：${if (versionManager.selectedVersion != null) "缺少外观映射" else "模拟协议 Effect/Appr 映射未命中"}。"
                    stopResolvedPreview()
                }
                item is CatalogItem.Monster -> {
                    status.text = "${item.displayName}（${detail}）：映射命中；WIL=${result.wilName}, raw=${result.startRawIdx}, frames=${result.frameCount}。怪物还缺少已核验的方向/动作表，暂不按单方向假播。"
                    stopResolvedPreview()
                }
                else -> {
                    loop = result.loop
                    status.text = "${item.displayName}（${detail}）：映射命中；WIL=${result.wilName}, raw=${result.startRawIdx}, frames=${result.frameCount}, blend=${result.blendMode}, delay=${result.frameDelayMs}ms。正在预加载固定位置技能帧序列。"
                    startResolvedPreview(result, previewLabel = "固定位置技能")
                }
            }
            return
        }
        if (index !in groups.indices) return
        selected = index
        resolved = null
        val group = groups[index]
        if (group.frameDelayMs != null && group.skip != null && group.directionCount != null) {
            startConfiguredGroupPreview(group, true)
        } else {
            stopResolvedPreview()
            updateStatus()
        }
    }

    private fun stopResolvedPreview() {
        playbackGeneration++
        preview.unbindAnimation()
        activePlayer = null
        activeSpec = null
        activeDirection = 0
    }

    private fun startConfiguredGroupPreview(group: AnimGroup, useGroupLoop: Boolean) {
        val delay = group.frameDelayMs
        val skip = group.skip
        val directions = group.directionCount
        if (delay == null || skip == null || directions == null) {
            status.text = "${group.name}：缺少明确的帧间隔、skip 或方向数，不猜测播放参数。"
            stopResolvedPreview()
            return
        }
        val blend = when (group.blendMode.lowercase()) {
            "normal", "alpha", "0" -> 0
            "add", "additive", "1" -> 1
            else -> {
                status.text = "${group.name}：未知混合模式 ${group.blendMode}，停止播放。"
                stopResolvedPreview()
                return
            }
        }
        if (useGroupLoop) loop = group.loop
        val result = ProtoAnimResult(
            wilName = group.wilName,
            startRawIdx = group.startRawIndex,
            frameCount = group.frameCount,
            blendMode = blend,
            loop = loop,
            frameDelayMs = delay
        )
        startResolvedPreview(result, skip, directions, group.name)
    }

    private fun startResolvedPreview(
        result: ProtoAnimResult,
        skip: Int = 0,
        directionCount: Int = 1,
        previewLabel: String = "技能"
    ) {
        stopResolvedPreview()
        val generation = playbackGeneration
        val selectedIndex = selected
        status.text = "正在读取 ${result.wilName}：检查 WIL/WIX、动作帧范围并预加载…"
        Thread {
            val loaded = runCatching {
                val wil = activeDataRoot.listFiles()?.firstOrNull {
                    it.isFile && it.name.equals(result.wilName, ignoreCase = true)
                } ?: error("找不到素材库 ${result.wilName}")
                require(NativeDecoder.detectVariant(wil.absolutePath) == NativeDecoder.Variant.LEGACY) {
                    "只支持标准 #ILIB WIL，WILI 已拒绝"
                }
                val wix = activeDataRoot.listFiles()?.firstOrNull {
                    it.isFile && it.nameWithoutExtension.equals(wil.nameWithoutExtension, ignoreCase = true) &&
                        it.extension.equals("wix", ignoreCase = true)
                } ?: error("找不到 ${wil.nameWithoutExtension}.WIX 配套索引")
                val spec = MirActionSpec(
                    startRawIndex = result.startRawIdx,
                    frameCount = result.frameCount,
                    skip = skip,
                    frameDelayMs = result.frameDelayMs,
                    directionCount = directionCount,
                    loop = loop
                )
                val existing = activeRepository?.takeIf { it.matches(wil.absolutePath, wix.absolutePath) }
                val repository = existing ?: WilFrameGroupRepository(
                    wil.absolutePath, wix.absolutePath, preview::releaseEvictedSprites
                )
                val created = existing == null
                val ready = try {
                    repository.preloadActionGroup(selectedIndex.coerceAtLeast(0), spec, result.blendMode).get()
                } catch (error: Throwable) {
                    if (created) repository.close()
                    throw error
                }
                if (!ready) {
                    if (created) repository.close()
                    error("帧组无法载入（索引越界、解码失败或超过 32 MiB 缓存上限）")
                }
                Triple(repository, spec, wil.name to created)
            }
            runOnUiThread {
                if (generation != playbackGeneration || selected != selectedIndex) {
                    loaded.getOrNull()?.let { (repository, _, metadata) ->
                        if (metadata.second) repository.close()
                    }
                    return@runOnUiThread
                }
                loaded.onFailure { error ->
                    status.text = "素材播放失败：${error.message ?: error.javaClass.simpleName}"
                }.onSuccess { (repository, spec, metadata) ->
                    val (wilName, created) = metadata
                    if (created) {
                        activeRepository?.takeIf { it !== repository }?.close()
                        activeRepository = repository
                    }
                    activeSpec = spec
                    activeDirection = 0
                    activePlayer = MirActionPlayer(spec, speed)
                    bindActiveAction()
                    status.text = "${previewLabel} · ${wilName} · ${spec.frameCount} 帧/方向 · skip=${spec.skip} · 方向 1/${spec.directionCount} · ${spec.frameDelayMs}ms/帧 · ${speed}x · ${if (loop) "循环" else "单次"} · 真实 WIL/WIX 解码"
                }
            }
        }.start()
    }

    private fun bindActiveAction() {
        val player = activePlayer ?: return
        val spec = activeSpec ?: return
        val repository = activeRepository ?: return
        preview.bindAction(player, activeDirection) { rawIndex ->
            listOfNotNull(repository.frameForAction(spec, rawIndex))
        }
    }

    private fun cycleDirection() {
        val spec = activeSpec ?: return
        activeDirection = (activeDirection + 1) % spec.directionCount
        bindActiveAction()
        status.text = "方向 ${activeDirection + 1}/${spec.directionCount} · ${spec.frameCount} 帧 · ${spec.frameDelayMs}ms/帧"
    }

    private fun updateStatus() {
        val item = catalogItems.getOrNull(selected)
        if (item != null) {
            val result = resolved
            status.text = if (result == null) "${item.displayName} · ${if (versionManager.selectedVersion != null) "缺少外观映射" else "映射未命中"} · ${speed}x · ${if (loop) "循环" else "单次"}"
            else if (item is CatalogItem.Monster) "${item.displayName} · 怪物动作表待核验 · ${speed}x"
            else "${item.displayName} · ${result.frameCount} 帧 · ${speed}x · ${if (loop) "循环" else "单次"}；准备播放"
            return
        }
        val group = groups.getOrNull(selected)
        status.text = if (group == null) "请将 Database.mdb 和映射 CSV 放入 Data 目录" else
            if (group.frameDelayMs == null || group.skip == null || group.directionCount == null)
                "${group.name} · ${group.frameCount} 帧 · 缺少明确的 frameDelayMs/skip/directionCount，不猜测播放速度"
            else "${group.name} · ${group.frameCount} 帧/方向 · skip=${group.skip} · ${group.directionCount} 方向 · ${group.frameDelayMs}ms · ${speed}x"
    }

}
