package com.ybmir2.preview

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import com.ybmir2.preview.index.ProtoAnimResult
import com.ybmir2.preview.index.MagicItem
import com.ybmir2.preview.index.MonsterItem
import com.ybmir2.preview.version.VersionManager
import com.ybmir2.preview.playback.MirActionPlayer
import com.ybmir2.preview.playback.MirActionResolver
import com.ybmir2.preview.playback.MirActionTable
import com.ybmir2.preview.playback.MirActionTableEntry
import com.ybmir2.preview.playback.MirActionSpec
import com.ybmir2.preview.playback.MirActionLookupKey
import com.ybmir2.preview.engine.scheduler.PreviewAction
import com.ybmir2.preview.playback.WilFrameGroupRepository
import com.ybmir2.preview.renderer.GLRenderSurfaceView
import com.ybmir2.preview.renderer.GLSprite
import com.ybmir2.preview.mapping.AppearanceMapping
import java.io.File

class MainActivity : Activity() {
    private val defaultDataRoot = File("/storage/emulated/0/mir2/Data")
    private var activeDataRoot = defaultDataRoot
    private val versionManager = VersionManager()
    // Only the explicit action_lookup.json importer can populate this table; no defaults are inferred.
    private var mirActionResolver = MirActionResolver(MirActionTable { null })
    private var actionTableStatus = "动作表未加载"
    private var importedActionEntries = emptyList<Pair<MirActionLookupKey, MirActionTableEntry>>()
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
    private var activeBlendMode: Int = 0
    private var activeLayer: Int = 0
    private var activeHotspotOffsetX: Int = 0
    private var activeHotspotOffsetY: Int = 0
    private var playbackGeneration = 0
    private lateinit var status: TextView
    private lateinit var listPanel: LinearLayout
    private var selected = -1
    private var activeRawWil: String? = null
    private var rawFrameCount = 0
    private var rawFrameIndex = 0
    private var rawDiagnosticPlaying = false
    private val rawPlaybackHandler = Handler(Looper.getMainLooper())
    private val rawPlaybackRunnable = Runnable {
        if (rawDiagnosticPlaying && rawFrameCount > 0) {
            rawFrameIndex = if (rawFrameIndex + 1 < rawFrameCount) rawFrameIndex + 1 else if (loop) 0 else rawFrameCount - 1
            if (!loop && rawFrameIndex == rawFrameCount - 1) rawDiagnosticPlaying = false
            renderRawFrame()
        }
    }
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
        stopRawDiagnosticPlayback()
        if (::preview.isInitialized) preview.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        stopRawDiagnosticPlayback()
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
        versionPicker = Spinner(this).apply {
            setPopupBackgroundDrawable(ColorDrawable(Color.rgb(34, 37, 44)))
        }
        root.addView(versionPicker, LinearLayout.LayoutParams(-1, -2))
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER }
        fun button(label: String, action: () -> Unit) {
            controls.addView(Button(this@MainActivity).apply {
                text = label
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        button("上一个") { if (activeRawWil != null) stepRawFrame(-1) else select(selected - 1) }
        button("播放/暂停") {
            if (activeRawWil != null) {
                if (rawDiagnosticPlaying) stopRawDiagnosticPlayback() else startRawDiagnosticPlayback()
            } else {
                activePlayer?.let { it.playing = !it.playing }
                updateStatus()
            }
        }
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
        button("下一个") { if (activeRawWil != null) stepRawFrame(1) else select(selected + 1) }
        root.addView(controls)
        listPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = android.widget.ScrollView(this).apply { addView(listPanel) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 2f))
        setContentView(root)
    }

    private fun loadIndex() {
        loadVersionOptions()
        if (!activeDataRoot.isDirectory) {
            status.text = "未找到客户端素材目录：${activeDataRoot.path}"
            listPanel.removeAllViews()
            return
        }

        // Public client resources are scanned directly. No MDB, CSV, or converted index
        // is consulted; appearance mappings come only from appearance_base.json.
        mappingLoaded = true
        actionTableStatus = loadActionLookupTable()
        groups.clear()
        groups += indexLoader.loadAllGroups(activeDataRoot)
        catalogItems.clear()
        activeRawWil = null
        rawFrameCount = 0

        val scanned = activeDataRoot.listFiles()?.filter {
            it.isFile && it.extension.equals("wil", true)
        }.orEmpty()
        val rawLibraries = scanned.mapNotNull { wil ->
            val wix = activeDataRoot.listFiles()?.firstOrNull {
                it.isFile && it.nameWithoutExtension.equals(wil.nameWithoutExtension, true) &&
                    it.extension.equals("wix", true)
            }
            wix?.let { wil.name to it.name }
        }
        val paired = rawLibraries.size

        listPanel.removeAllViews()
        groups.forEachIndexed { index, group ->
            addListRow("${group.name}  [${group.type}]  ${group.comment}") { select(index) }
        }
        rawLibraries.forEach { (wilName, wixName) ->
            addListRow("原始素材库：$wilName  ·  $wixName  ·  点击浏览真实帧") { openRawLibrary(wilName) }
        }
        appendImportedActionRows()
        status.text = "客户端素材：WIL ${scanned.size} 个，配套 WIX：${paired} 对；可逐帧浏览原始素材。$actionTableStatus"
        if (groups.isNotEmpty()) select(0)
    }

    /**
     * Imports only the explicit action_lookup.json beside the selected client Data.
     * Missing/invalid files leave an empty resolver; there is no inferred fallback.
     */
    private fun loadActionLookupTable(): String {
        val file = File(activeDataRoot, "action_lookup.json")
        if (!file.isFile) {
            mirActionResolver = MirActionResolver(MirActionTable { null })
            importedActionEntries = emptyList()
            return "动作表缺失（${file.path}）；正式动作保持阻塞"
        }
        return runCatching {
            val imported = com.ybmir2.preview.playback.MirActionJsonCodec.parse(file.readText())
            mirActionResolver = MirActionResolver(imported.table)
            importedActionEntries = imported.entries
            "已导入动作表 ${imported.entryCount} 条；每条仍须 verified=true 且证据有效"
        }.getOrElse { error ->
            mirActionResolver = MirActionResolver(MirActionTable { null })
            importedActionEntries = emptyList()
            "动作表导入失败：${error.message ?: error.javaClass.simpleName}；正式动作保持阻塞"
        }
    }

    private fun loadVersionOptions() {
        if (versionPickerInitialized) return
        versions = versionManager.scanVersionList()
        val labels = listOf("公共素材 / 默认版本") + versions.map { it.name }
        versionPicker.adapter = object : ArrayAdapter<String>(
            this,
            android.R.layout.simple_spinner_item,
            labels
        ) {
            private fun whiteTextView(convertView: View?): TextView {
                val textView = (convertView as? TextView) ?: TextView(this@MainActivity)
                textView.setTextColor(Color.WHITE)
                textView.textSize = 15f
                textView.setPadding(12, 12, 12, 12)
                textView.setBackgroundColor(Color.rgb(34, 37, 44))
                return textView
            }

            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View =
                whiteTextView(convertView).apply { text = getItem(position) }

            override fun getDropDownView(position: Int, convertView: View?, parent: android.view.ViewGroup): View =
                whiteTextView(convertView).apply { text = getItem(position) }
        }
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
                    mappingLoaded = true
                    actionTableStatus = loadActionLookupTable()
                    activeRawWil = null
                    rawFrameCount = 0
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
                    appendImportedActionRows()
                    val warning = loaded.warnings.joinToString("；").let {
                        if (it.isBlank()) "" else "；$it"
                    }
                    status.text = "版本 ${info.name}：只读怪物 ${loaded.monsters.size} 条、技能 ${loaded.magic.size} 条；素材目录 ${activeDataRoot.path}$warning；$actionTableStatus"
                    if (catalogItems.isNotEmpty()) select(0)
                }
            }
        }.start()
    }

    /** Open a real WIL/WIX pair without inventing action or direction metadata. */
    private fun openRawLibrary(wilName: String) {
        stopRawDiagnosticPlayback()
        status.text = "正在检查原始素材库 $wilName 的 WIL/WIX 索引…"
        Thread {
            val result = runCatching {
                val pair = versionManager.resolveWilWixPair(wilName) ?: run {
                    val wil = activeDataRoot.listFiles()?.firstOrNull { it.isFile && it.name.equals(wilName, true) } ?: error("找不到 $wilName")
                    val wix = activeDataRoot.listFiles()?.firstOrNull { it.isFile && it.nameWithoutExtension.equals(wil.nameWithoutExtension, true) && it.extension.equals("wix", true) } ?: error("找不到 ${wil.nameWithoutExtension}.WIX")
                    wil to wix
                }
                require(NativeDecoder.detectVariant(pair.first.absolutePath) == NativeDecoder.Variant.LEGACY) {
                    "只支持标准 #ILIB WIL；WILI 或未知格式不参与浏览"
                }
                val count = NativeDecoder.frameCount(pair.first.absolutePath, pair.second.absolutePath)
                require(count > 0) { "WIX 未提供有效帧索引" }
                count
            }
            runOnUiThread {
                result.onFailure { error -> status.text = "素材库打开失败：${error.message ?: error.javaClass.simpleName}" }
                    .onSuccess { count -> activeRawWil = wilName; rawFrameCount = count; rawFrameIndex = 0; renderRawFrame() }
            }
        }.start()
    }

    /** Diagnostic-only single-frame decode. It never constructs MirActionSpec or starts MirActionPlayer. */
    private fun renderRawFrame() {
        val wilName = activeRawWil ?: return
        if (rawFrameCount <= 0 || rawFrameIndex !in 0 until rawFrameCount) return
        val requestedIndex = rawFrameIndex
        playbackGeneration++
        val generation = playbackGeneration
        preview.unbindAnimation()
        activePlayer = null
        activeSpec = null
        activeBlendMode = 0
        activeLayer = 0
        activeHotspotOffsetX = 0
        activeHotspotOffsetY = 0
        status.text = "原始帧诊断：正在解码 $wilName · ${requestedIndex + 1}/$rawFrameCount"
        Thread {
            val decoded = runCatching {
                val pair = versionManager.resolveWilWixPair(wilName) ?: run {
                    val wil = activeDataRoot.listFiles()?.firstOrNull {
                        it.isFile && it.name.equals(wilName, true)
                    } ?: error("找不到 $wilName")
                    val wix = activeDataRoot.listFiles()?.firstOrNull {
                        it.isFile && it.nameWithoutExtension.equals(wil.nameWithoutExtension, true) &&
                            it.extension.equals("wix", true)
                    } ?: error("找不到配套 WIX")
                    wil to wix
                }
                NativeDecoder.decodeFrame(pair.first.absolutePath, pair.second.absolutePath, requestedIndex)
                    ?: error("原始帧解码失败：$requestedIndex")
            }
            runOnUiThread {
                if (generation != playbackGeneration || activeRawWil != wilName || rawFrameIndex != requestedIndex) return@runOnUiThread
                decoded.onFailure { error ->
                    status.text = "原始帧诊断失败：${error.message ?: error.javaClass.simpleName}"
                    stopRawDiagnosticPlayback()
                }.onSuccess { frame ->
                    preview.bindStaticSprite(
                        GLSprite(frame.rgba, frame.width, frame.height, frame.hotX, frame.hotY, 0)
                    )
                    status.text = "原始素材连续诊断 · $wilName · ${requestedIndex + 1}/$rawFrameCount · ${frame.width}×${frame.height} · hot(${frame.hotX},${frame.hotY}) · 非原版动作"
                    if (rawDiagnosticPlaying) rawPlaybackHandler.postDelayed(rawPlaybackRunnable, 120L)
                }
            }
        }.start()
    }

    private fun stepRawFrame(delta: Int) {
        stopRawDiagnosticPlayback()
        if (rawFrameCount <= 0) return
        rawFrameIndex = (rawFrameIndex + delta).coerceIn(0, rawFrameCount - 1)
        renderRawFrame()
    }

    /** Sequential diagnostic sweep through raw WIL indices; this is not native action playback. */
    private fun startRawDiagnosticPlayback() {
        if (activeRawWil == null || rawFrameCount <= 0) return
        rawPlaybackHandler.removeCallbacks(rawPlaybackRunnable)
        rawDiagnosticPlaying = true
        renderRawFrame()
    }

    private fun stopRawDiagnosticPlayback() {
        rawDiagnosticPlaying = false
        rawPlaybackHandler.removeCallbacks(rawPlaybackRunnable)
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
        stopRawDiagnosticPlayback()
        activeRawWil = null
        if (catalogItems.isNotEmpty()) {
            if (index !in catalogItems.indices) return
            selected = index
            val item = catalogItems[index]
            resolved = when (item) {
                is CatalogItem.Magic -> appearanceMapping.resolveMagic(item.item.effect)
                is CatalogItem.Monster -> appearanceMapping.resolveMonster(item.item.appr)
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
        activeBlendMode = 0
        activeLayer = 0
        activeHotspotOffsetX = 0
        activeHotspotOffsetY = 0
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

    /**
     * Legacy mapping rows are not an original action table. They lack verified
     * direction stride, action segmentation, layer and hotspot mapping, so they
     * are deliberately blocked from the formal player.
     */
    private fun startResolvedPreview(
        result: ProtoAnimResult,
        skip: Int = 0,
        directionCount: Int = 1,
        previewLabel: String = "技能"
    ) {
        stopResolvedPreview()
        status.text = "$previewLabel：资料缺失，ProtoAnimResult 不能直接构造正式动作。需要经过 MirActionResolver 的已核验动作表解析。"
    }

    /**
     * Formal action requests must pass through MirActionResolver. The current table
     * adapter is intentionally empty, so this remains visibly blocked rather than
     * treating an appearance mapping or contiguous WIL indices as action metadata.
     */
    /** Shows only rows that were explicitly imported; no directions are synthesized. */
    private fun appendImportedActionRows() {
        importedActionEntries.forEach { (key, _) ->
            addListRow("已导入动作：Appr ${key.appr} · ${key.actionType} · Dir ${key.direction}") {
                resolveAndPlayOriginalAction(key.appr, key.actionType, key.direction)
            }
        }
    }

    /**
     * Resolves one direction by the exact (appr, semantic action, direction) key.
     * The verified table row supplies the WIL name and explicit frame list.
     */
    private fun resolveAndPlayOriginalAction(appr: Int, actionType: PreviewAction, direction: Int) {
        stopRawDiagnosticPlayback()
        activeRawWil = null
        stopResolvedPreview()
        val key = MirActionLookupKey(appr, actionType, direction)
        val entry = mirActionResolver.findEntry(key)
        if (entry == null) {
            status.text = "正式动作阻塞：动作表缺少 appr=$appr / $actionType / dir=$direction 条目。"
            return
        }
        Thread {
            val result = runCatching {
                val pair = versionManager.resolveWilWixPair(entry.wilName) ?: run {
                    val wil = activeDataRoot.listFiles()?.firstOrNull {
                        it.isFile && it.name.equals(entry.wilName, ignoreCase = true)
                    } ?: error("找不到素材库 ${entry.wilName}")
                    val wix = activeDataRoot.listFiles()?.firstOrNull {
                        it.isFile && it.nameWithoutExtension.equals(wil.nameWithoutExtension, ignoreCase = true) &&
                            it.extension.equals("wix", ignoreCase = true)
                    } ?: error("找不到配套 WIX")
                    wil to wix
                }
                val frameCount = NativeDecoder.frameCount(pair.first.absolutePath, pair.second.absolutePath)
                mirActionResolver.resolve(key, frameCount)
            }
            runOnUiThread {
                result.onFailure { error ->
                    status.text = "正式动作解析失败：${error.message ?: error.javaClass.simpleName}"
                }.onSuccess { resolution ->
                    when (resolution) {
                        is MirActionResolver.Resolution.Blocked ->
                            status.text = "正式动作阻塞：${resolution.reason}。不使用猜测参数。"
                        is MirActionResolver.Resolution.Resolved -> startResolvedPreview(resolution.action)
                    }
                }
            }
        }.start()
    }

    /** The only entry point allowed to construct and start the formal action player. */
    private fun startResolvedPreview(action: com.ybmir2.preview.playback.ResolvedMirAction) {
        stopResolvedPreview()
        val generation = playbackGeneration
        val selectedIndex = selected
        val spec = action.spec
        status.text = "正在解析已核验动作 ${action.key}…"
        Thread {
            val loaded = runCatching {
                val resourcePair = versionManager.resolveWilWixPair(action.wilName)
                    ?: run {
                        val wil = activeDataRoot.listFiles()?.firstOrNull {
                            it.isFile && it.name.equals(action.wilName, ignoreCase = true)
                        } ?: error("找不到素材库 ${action.wilName}")
                        val wix = activeDataRoot.listFiles()?.firstOrNull {
                            it.isFile && it.nameWithoutExtension.equals(wil.nameWithoutExtension, ignoreCase = true) &&
                                it.extension.equals("wix", ignoreCase = true)
                        } ?: error("找不到配套 WIX")
                        wil to wix
                    }
                require(NativeDecoder.detectVariant(resourcePair.first.absolutePath) == NativeDecoder.Variant.LEGACY) {
                    "只支持标准 #ILIB WIL，WILI 已拒绝"
                }
                val existing = activeRepository?.takeIf {
                    it.matches(resourcePair.first.absolutePath, resourcePair.second.absolutePath)
                }
                val repository = existing ?: WilFrameGroupRepository(
                    resourcePair.first.absolutePath, resourcePair.second.absolutePath, preview::releaseEvictedSprites
                )
                val created = existing == null
                val ready = try {
                    repository.preloadActionGroup(
                        selectedIndex.coerceAtLeast(0), spec, action.blendMode,
                        action.layer, action.hotspotOffsetX, action.hotspotOffsetY
                    ).get()
                } catch (error: Throwable) {
                    if (created) repository.close()
                    throw error
                }
                if (!ready) {
                    if (created) repository.close()
                    error("已核验动作帧组载入失败或超过 32 MiB 缓存上限")
                }
                Triple(repository, resourcePair.first.name, created)
            }
            runOnUiThread {
                if (generation != playbackGeneration || selected != selectedIndex) {
                    loaded.getOrNull()?.let { (repository, _, created) -> if (created) repository.close() }
                    return@runOnUiThread
                }
                loaded.onFailure { error ->
                    status.text = "正式动作播放失败：${error.message ?: error.javaClass.simpleName}"
                }.onSuccess { (repository, wilName, created) ->
                    if (created) {
                        activeRepository?.takeIf { it !== repository }?.close()
                        activeRepository = repository
                    }
                    activeSpec = spec
                    activeBlendMode = action.blendMode
                    activeLayer = action.layer
                    activeHotspotOffsetX = action.hotspotOffsetX
                    activeHotspotOffsetY = action.hotspotOffsetY
                    activePlayer = MirActionPlayer(spec, speed)
                    bindActiveAction()
                    status.text = "正式动作 · ${action.key} · $wilName · ${spec.frameCount} 帧 · ${spec.frameDelayMs}ms · layer=${action.layer} · hotspotOffset=(${action.hotspotOffsetX},${action.hotspotOffsetY})（仅保留元数据，坐标约定待原版证据） · ${action.evidence.sourcePath}#${action.evidence.locator}"
                }
            }
        }.start()
    }
    private fun bindActiveAction() {
        val player = activePlayer ?: return
        val spec = activeSpec ?: return
        val repository = activeRepository ?: return
        preview.bindAction(player) { rawIndex ->
            listOfNotNull(repository.frameForAction(
                spec, rawIndex, activeBlendMode,
                activeLayer, activeHotspotOffsetX, activeHotspotOffsetY
            ))
        }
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
        status.text = if (group == null) "未选择可播放帧组。请检查 /storage/emulated/0/mir2/Data 中的 WIL/WIX 素材，以及版本目录中的 DBC/Monster.DB。" else
            if (group.frameDelayMs == null || group.skip == null || group.directionCount == null)
                "${group.name} · ${group.frameCount} 帧 · 缺少明确的 frameDelayMs/skip/directionCount，不猜测播放速度"
            else "${group.name} · ${group.frameCount} 帧/方向 · skip=${group.skip} · ${group.directionCount} 方向 · ${group.frameDelayMs}ms · ${speed}x"
    }

}
