package com.ybmir2.preview

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.TextView
import android.widget.Spinner
import android.widget.ArrayAdapter
import android.os.SystemClock
import com.ybmir2.preview.resource.FrameGroupDef
import com.ybmir2.preview.resource.FramePlayMode
import com.ybmir2.preview.playback.AnimPlayer
import androidx.appcompat.app.AppCompatActivity
import com.ybmir2.preview.jni.NativeSpriteBridge
import com.ybmir2.preview.logic.SafAssetFileManager
import com.ybmir2.preview.ui.PreviewGLView
import com.ybmir2.preview.resource.IndexedFrameConverter
import com.ybmir2.preview.resource.NativeWilSpriteSession
import com.ybmir2.preview.playback.AnimationGroupFrameCache
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var assets: SafAssetFileManager
    private lateinit var frameCache: AnimationGroupFrameCache
    private lateinit var statusText: TextView
    private var glView: PreviewGLView? = null
    private val ioExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var refreshGeneration = 0
    private var isActivityDestroyed = false
    @Volatile private var activeFrameCount = 0
    @Volatile private var activePalette: ByteArray? = null
    private var currentFrameIndex = 0
    private var loopEnabled = true
    private var playing = false
    private val speeds = floatArrayOf(0.25f, 0.5f, 1f, 1.5f, 2f, 3f, 4f)
    private var speedIndex = 2
    private var activeGroups: List<FrameGroupDef> = emptyList()
    private var activeCompositions: List<com.ybmir2.preview.resource.LayerCompositionCatalog.Composition> = emptyList()
    private var selectedComposition: com.ybmir2.preview.resource.LayerCompositionCatalog.Composition? = null
    private var updatingCompositionSpinner = false
    private var updatingGroupSpinner = false
    private var compositionRenderFailureReported = false
    private var selectedGroupIndex = -1
    private var activeGroup: FrameGroupDef? = null
    private var animPlayer: AnimPlayer? = null
    private var groupLoadGeneration = 0
    private var frameRequestGeneration = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        glView = findViewById(R.id.glView)
        assets = SafAssetFileManager(this)
        frameCache = AnimationGroupFrameCache(NativeWilSpriteSession(assets))
        statusText = findViewById(R.id.statusText)
        findViewById<Button>(R.id.chooseFolderButton).setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
            }
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_PICK_TREE)
        }
        bindPlaybackControls()
        requestStorageAccessIfNeeded()
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        if (::statusText.isInitialized) refreshStatus()
    }

    override fun onPause() {
        glView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        isActivityDestroyed = true
        refreshGeneration++
        mainHandler.removeCallbacksAndMessages(null)
        frameCache.clearAll()
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    @Deprecated("Uses the platform document-tree picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_PICK_TREE && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            runCatching { assets.rememberTree(uri) }
                .onSuccess { refreshStatus() }
                .onFailure { statusText.text = "目录授权失败：${it.message}" }
        }
    }

    /** Requests broad shared-storage access for the fixed Mir2 data directory. SAF remains available as fallback. */
    private fun requestStorageAccessIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) return
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + packageName)
                )
                startActivityForResult(intent, REQUEST_ALL_FILES_ACCESS)
            }.onFailure {
                statusText.text = "无法打开所有文件访问设置；可使用下方 SAF 目录选择。"
            }
        } else if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), REQUEST_LEGACY_STORAGE)
        }
    }

    /**
     * SAF providers may perform slow disk/cloud work. Keep directory enumeration and the
     * readability probe off the UI thread; generation checks discard stale results after
     * a newer refresh or Activity destruction.
     */
    private fun refreshStatus() {
        val native = runCatching { NativeSpriteBridge.nativeVersion() }.getOrDefault(-1)
        val generation = ++refreshGeneration
        statusText.text = "Native: $native\n正在扫描素材目录……"
        ioExecutor.execute {
            val files = assets.listWilAssets()
            val scanError = assets.lastScanError
            val savedTree = assets.savedTree()
            val location = assets.displayLocation()
            val paired = files.count { it.hasWixIndex }
            val missingIndex = files.size - paired
            var discoveredGroups: List<FrameGroupDef> = emptyList()
            var discoveredCompositions: List<com.ybmir2.preview.resource.LayerCompositionCatalog.Composition> = emptyList()
            var decodedPreview: com.ybmir2.preview.resource.RgbaSpriteFrame? = null
            val status = when {
                savedTree == null && location == "未选择素材目录" -> "固定目录不可用，请授权并确认 /storage/emulated/0/mir2/Data 存在；也可手动选择素材目录。"
                scanError != null -> "读取素材目录失败：$scanError"
                files.isEmpty() -> "已授权目录，但未发现 WIL 文件。请确认选择的是素材目录本身。"
                else -> "发现 ${files.size} 个 WIL 文件，其中 ${paired} 个有同名 WIX 索引，${missingIndex} 个缺少 WIX。仅对通过索引校验的文件生成预览分组；这些分组不是原版动作映射。"
            }
            val ioStatus = when {
                scanError != null || files.isEmpty() -> ""
                else -> {
                    val first = files.first()
                    val readability = if (assets.probeAssetReadable(first.wilName)) {
                        "\n文件流检查：${first.wilName} 可打开并读取首字节（仅验证 I/O）。"
                    } else {
                        "\n文件流检查失败：${assets.lastOpenError ?: "未知错误"}"
                    }
                    val pairedAssets = files.filter { it.hasWixIndex }
                    val wixResults = pairedAssets.map { asset ->
                        val verified = assets.verifyWixIndex(asset.wilName)
                        Triple(asset.wilName, verified, assets.lastOpenError)
                    }
                    val validCount = wixResults.count { it.second != null }
                    val failed = wixResults.filter { it.second == null }
                    val firstVerified = wixResults.firstOrNull { it.second != null }
                    val firstFailure = failed.firstOrNull()
                    val indexSummary = when {
                        pairedAssets.isEmpty() -> "无同名 WIX 文件。"
                        failed.isEmpty() -> "${validCount}/${pairedAssets.size} 个 WIX 索引全部通过校验。"
                        else -> "${validCount}/${pairedAssets.size} 个 WIX 索引通过，${failed.size} 个失败。"
                    }
                    val indexDetail = when {
                        firstVerified != null -> {
                            val info = firstVerified.second!!
                            "示例 ${firstVerified.first}：${info.entryCount} 个原始偏移，WIL 长度 ${info.wilLength} 字节。"
                        }
                        firstFailure != null -> "首个失败 ${firstFailure.first}：${firstFailure.third ?: "未知错误"}"
                        else -> ""
                    }
                    // Group ranges are authored against original WIX entry numbers (rawIndex),
                    // not the compact count of entries surviving validation.
                    val frameCountsByWil = wixResults.mapNotNull { (name, verified, _) ->
                        verified?.let { name.lowercase(java.util.Locale.ROOT) to it.totalEntryCount }
                    }.toMap()
                    decodedPreview = firstVerified?.let { (wilName, verification, _) ->
                        runCatching {
                            val info = requireNotNull(verification)
                            val descriptor = assets.openWilFileDescriptor(wilName)
                                ?: error(assets.lastOpenError ?: "WIL descriptor unavailable")
                            val opened = descriptor.use {
                                NativeSpriteBridge.nativeOpenWilFd(it.fd, info.wilLength, info.rawOffsets)
                            }
                            check(opened) { "Native WIL header/frame validation failed" }
                            val firstRawIndex = 0
                            val firstEntry = info.entries.firstOrNull { it.rawIndex == firstRawIndex }
                                ?: error("first raw WIX entry is invalid or filtered")
                            android.util.Log.i(
                                "Mir2Preview",
                                "[FRAME_0] wil=$wilName rawIndex=${firstEntry.rawIndex} validIndex=${firstEntry.validIndex} offset=${firstEntry.offset}"
                            )
                            val indexed = NativeSpriteBridge.nativeDecodeIndexedFrame(firstEntry.validIndex)
                                ?: error("first WIL frame record is invalid")
                            val palette = NativeSpriteBridge.nativePaletteBgra()
                                ?: error("embedded WIL palette unavailable")
                            activePalette = palette
                            activeFrameCount = NativeSpriteBridge.nativeFrameCount()
                            currentFrameIndex = 0
                            IndexedFrameConverter.toRgba(indexed, palette)
                        }.onFailure {
                            android.util.Log.w("Mir2Preview", "First frame decode failed: " + wilName, it)
                        }.getOrNull()
                    }
                    val csvText = assets.readAnimGroupCsv()
                    val csvReadError = assets.lastOpenError
                    val catalog = com.ybmir2.preview.resource.FrameGroupCatalog.load(
                        csvText, frameCountsByWil
                    )
                    discoveredGroups = catalog.groups
                    val catalogStatus = when {
                        catalog.usedExternalCsv ->
                            "\n分组目录：已加载用户提供的 anim_group.csv，共 ${catalog.groups.size} 组。"
                        catalog.warning != null ->
                            "\n分组目录：${catalog.warning}；当前生成 ${catalog.groups.size} 个连续帧预览组（非原版动作映射）。"
                        else ->
                            "\n分组目录：生成 ${catalog.groups.size} 个连续帧预览组（非原版动作映射）。"
                    } + if (csvReadError != null) "\nCSV读取错误：$csvReadError" else ""
                    val layerCsv = assets.readAnimLayerSetCsv()
                    val layerCsvError = assets.lastOpenError
                    val compositions = com.ybmir2.preview.resource.LayerCompositionCatalog.load(
                        layerCsv, catalog.groups
                    )
                    discoveredCompositions = compositions.compositions
                    val compositionStatus = when {
                        compositions.usedExternalCsv ->
                            "\n显式图层组合：已校验并可同步预览 ${compositions.compositions.size} 组；仅使用配置明确声明的成员。"
                        else ->
                            "\n显式图层组合：${compositions.warning ?: "未配置"}；不会自动拼接帧组。"
                    } + if (layerCsvError != null) "\n图层配置读取错误：$layerCsvError" else ""
                    val frameStatus = decodedPreview?.let {
                        "\n真实首帧解码：" + it.width + "×" + it.height + "，hotX=" + it.hotX + "，hotY=" + it.hotY + "。"
                    } ?: "\n真实首帧解码未成功： " + (assets.lastOpenError ?: "无可用的有效 WIL/WIX 配对")
                    val indexStatus = "\nWIX 索引校验：$indexSummary $indexDetail$frameStatus$catalogStatus$compositionStatus"
                    readability + indexStatus
                }
            }
            val sampleList = files.take(8).joinToString("\n") { asset ->
                "• ${asset.wilName}" + if (asset.hasWixIndex) "" else "（缺少同名 WIX）"
            }
            val remainder = (files.size - 8).coerceAtLeast(0)
            val listing = if (sampleList.isEmpty()) "" else "\n文件示例：\n$sampleList" +
                if (remainder > 0) "\n……另有 $remainder 个文件" else ""
            val result = "Native: $native\n目录：$location\n$status$ioStatus$listing"
            val displayFrame = decodedPreview
            runOnUiThread {
                if (!isActivityDestroyed && generation == refreshGeneration) {
                    statusText.text = result
                    displayFrame?.let {
                        glView?.showFrame(it.width, it.height, it.rgba, it.hotX, it.hotY, 0)
                        findViewById<TextView>(R.id.frameInfoText).text =
                            "帧：0 / " + (activeFrameCount - 1).coerceAtLeast(0) + "  热点：" + it.hotX + ", " + it.hotY
                    }
                    installGroups(discoveredGroups, discoveredCompositions)
                }
            }
        }
    }

    private val playbackTick = object : Runnable {
        override fun run() {
            if (!playing) return
            val group = activeGroup ?: return
            val player = animPlayer ?: return
            player.tick(SystemClock.uptimeMillis(), speeds[speedIndex], forceOnce = !loopEnabled)
            if (player.isFinished) {
                playing = false
                findViewById<Button>(R.id.playButton).text = "播放"
                return
            }
            val offset = player.currentFrameOffset
            if (selectedComposition != null) renderCompositionFrame(offset)
            else if (offset != currentFrameIndex - group.startFrame) requestFrame(offset)
            mainHandler.postDelayed(this, (group.intervalMs / speeds[speedIndex]).toLong().coerceAtLeast(16L))
        }
    }

    private fun installGroups(
        groups: List<FrameGroupDef>,
        compositions: List<com.ybmir2.preview.resource.LayerCompositionCatalog.Composition>
    ) {
        activeGroups = groups
        activeCompositions = compositions
        selectedComposition = null
        val spinner = findViewById<Spinner>(R.id.groupSpinner)
        val labels = groups.map { g ->
            "${g.name} · ${g.wilKey} · ${g.startFrame}+${g.totalFrame} · L${g.layer}"
        }
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        spinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (!updatingGroupSpinner && position != selectedGroupIndex) selectGroup(position)
            }
        }
        val compositionSpinner = findViewById<Spinner>(R.id.compositionSpinner)
        updatingCompositionSpinner = true
        compositionSpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            listOf("单组预览") + compositions.map { "${it.name} · ${it.members.size} 层" }
        )
        compositionSpinner.setSelection(0)
        updatingCompositionSpinner = false
        compositionSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (!updatingCompositionSpinner) {
                    if (position == 0) {
                        selectedComposition = null
                        if (selectedGroupIndex in activeGroups.indices) selectGroup(selectedGroupIndex)
                    } else selectComposition(position - 1)
                }
            }
        }
        if (groups.isNotEmpty()) {
            selectedGroupIndex = 0
            spinner.setSelection(0)
            selectGroup(0)
        } else {
            activeGroup = null
            statusText.append("\n没有可播放的帧组。请提供经过核验的 anim_group.csv 或检查有效 WIL/WIX。")
        }
    }

    private fun selectComposition(index: Int) {
        if (index !in activeCompositions.indices) return
        val composition = activeCompositions[index]
        val primary = composition.members.first()
        val primaryIndex = activeGroups.indexOfFirst { it.index == primary.index }
        if (primaryIndex !in activeGroups.indices) return
        selectedComposition = composition
        compositionRenderFailureReported = false
        selectedGroupIndex = primaryIndex
        updatingGroupSpinner = true
        findViewById<Spinner>(R.id.groupSpinner).setSelection(primaryIndex)
        updatingGroupSpinner = false
        playing = false
        mainHandler.removeCallbacks(playbackTick)
        findViewById<Button>(R.id.playButton).text = "播放"
        val generation = ++groupLoadGeneration
        frameRequestGeneration++
        activeGroup = primary
        animPlayer = AnimPlayer(primary)
        currentFrameIndex = primary.startFrame
        loopEnabled = primary.playMode == FramePlayMode.LOOP
        findViewById<Button>(R.id.loopButton).text = if (loopEnabled) "循环开" else "循环关"
        ioExecutor.execute {
            val loaded = runCatching {
                val memberIndices = composition.members.mapNotNull { member ->
                    activeGroups.indexOfFirst { it.index == member.index }.takeIf { it >= 0 }
                }.toSet()
                frameCache.setCenterGroupIndex(activeGroups, primaryIndex, memberIndices)
                buildCompositionLayers(composition, 0)
            }
            runOnUiThread {
                if (isActivityDestroyed || generation != groupLoadGeneration) return@runOnUiThread
                loaded.onSuccess { layers ->
                    glView?.showLayers(layers)
                    findViewById<TextView>(R.id.frameInfoText).text =
                        "${composition.name}  同步帧：0/${primary.totalFrame - 1}  图层：${layers.size}"
                    statusText.append("\n已启用显式组合：${composition.name}；成员来自 anim_layer_set.csv，非自动推断。")
                }.onFailure {
                    statusText.append("\n组合加载失败：${it.message}")
                }
            }
        }
    }

    private fun buildCompositionLayers(
        composition: com.ybmir2.preview.resource.LayerCompositionCatalog.Composition,
        offset: Int
    ): List<com.ybmir2.preview.ui.SpriteLayerFrame> {
        val acquired = mutableListOf<Pair<FrameGroupDef, Int>>()
        try {
            return composition.members.map { member ->
                val frameIndex = member.startFrame + offset.coerceIn(0, member.totalFrame - 1)
                val frame = frameCache.acquireFrame(member.wilKey, frameIndex)
                    ?: error("组合成员帧不在缓存内：${member.wilKey} #${frameIndex}（32 MiB预算可能不足）")
                acquired += member to frameIndex
                com.ybmir2.preview.ui.SpriteLayerFrame(
                    member.layer, frame.width, frame.height, frame.hotX, frame.hotY, frame.pixels
                )
            }
        } finally {
            acquired.forEach { (member, frameIndex) ->
                frameCache.releaseFrame(member.wilKey, frameIndex)
            }
        }
    }

    private fun renderCompositionFrame(offset: Int) {
        val composition = selectedComposition ?: return
        val generation = groupLoadGeneration
        val bounded = offset.coerceIn(0, composition.members.first().totalFrame - 1)
        val request = ++frameRequestGeneration
        ioExecutor.execute {
            val result = runCatching { buildCompositionLayers(composition, bounded) }
            runOnUiThread {
                if (isActivityDestroyed || generation != groupLoadGeneration ||
                    request != frameRequestGeneration || selectedComposition !== composition) return@runOnUiThread
                result.onSuccess { layers ->
                    glView?.showLayers(layers)
                    val primary = composition.members.first()
                    currentFrameIndex = primary.startFrame + bounded
                    findViewById<TextView>(R.id.frameInfoText).text =
                        "${composition.name}  同步帧：${bounded}/${primary.totalFrame - 1}  图层：${layers.size}"
                }.onFailure {
                    if (!compositionRenderFailureReported) {
                        compositionRenderFailureReported = true
                        statusText.append("\\n组合帧渲染暂停：${it.message}")
                    }
                }
            }
        }
    }

    private fun selectGroup(index: Int) {
        if (index !in activeGroups.indices) return
        selectedComposition = null
        updatingCompositionSpinner = true
        findViewById<Spinner>(R.id.compositionSpinner).setSelection(0)
        updatingCompositionSpinner = false
        selectedGroupIndex = index
        val group = activeGroups[index]
        playing = false
        mainHandler.removeCallbacks(playbackTick)
        findViewById<Button>(R.id.playButton).text = "播放"
        val generation = ++groupLoadGeneration
        frameRequestGeneration++
        statusText.append("\n正在打开帧组：${group.name}（${group.wilKey}）")
        ioExecutor.execute {
            val loaded = runCatching {
                frameCache.setCenterGroupIndex(activeGroups, index)
                val cached = frameCache.acquireFrame(group.wilKey, group.startFrame)
                    ?: error("帧组首帧未进入 32 MiB 缓存窗口；请检查帧组大小或素材")
                try {
                    cached
                } finally {
                    frameCache.releaseFrame(group.wilKey, group.startFrame)
                }
            }
            runOnUiThread {
                if (isActivityDestroyed || generation != groupLoadGeneration) return@runOnUiThread
                loaded.onSuccess { cachedFrame ->
                    val frame = com.ybmir2.preview.resource.RgbaSpriteFrame(cachedFrame.width, cachedFrame.height, cachedFrame.hotX, cachedFrame.hotY, cachedFrame.pixels)
                    activeGroup = group
                    animPlayer = AnimPlayer(group)
                    currentFrameIndex = group.startFrame
                    loopEnabled = group.playMode == FramePlayMode.LOOP
                    findViewById<Button>(R.id.loopButton).text = if (loopEnabled) "循环开" else "循环关"
                    glView?.showFrame(frame.width, frame.height, frame.rgba, frame.hotX, frame.hotY, group.layer)
                    findViewById<TextView>(R.id.frameInfoText).text =
                        "${group.name}  组帧：0/${group.totalFrame - 1}  全局帧：${group.startFrame}  热点：${frame.hotX}, ${frame.hotY}  层：${group.layer}"
                }.onFailure {
                    activeGroup = null
                    statusText.append("\n帧组加载失败：${it.message}")
                    android.util.Log.e("Mir2Preview", "Group load failed: ${group.name}", it)
                }
            }
        }
    }

    private fun bindPlaybackControls() {
        findViewById<Button>(R.id.previousGroupButton).setOnClickListener {
            if (activeGroups.isNotEmpty()) selectGroup((selectedGroupIndex - 1).coerceAtLeast(0))
        }
        findViewById<Button>(R.id.nextGroupButton).setOnClickListener {
            if (activeGroups.isNotEmpty()) selectGroup((selectedGroupIndex + 1).coerceAtMost(activeGroups.lastIndex))
        }
        findViewById<Button>(R.id.previousFrameButton).setOnClickListener {
            val group = activeGroup ?: return@setOnClickListener
            requestFrame((currentFrameIndex - group.startFrame - 1).coerceAtLeast(0))
        }
        findViewById<Button>(R.id.nextFrameButton).setOnClickListener {
            val group = activeGroup ?: return@setOnClickListener
            val offset = currentFrameIndex - group.startFrame
            requestFrame(if (loopEnabled) (offset + 1) % group.totalFrame else (offset + 1).coerceAtMost(group.totalFrame - 1))
        }
        findViewById<Button>(R.id.playButton).setOnClickListener {
            if (activeGroup == null) return@setOnClickListener
            playing = !playing
            (it as Button).text = if (playing) "暂停" else "播放"
            mainHandler.removeCallbacks(playbackTick)
            if (playing) {
                // Resume from the currently displayed frame rather than restarting the group.
                activeGroup?.let { group ->
                    animPlayer?.seek((currentFrameIndex - group.startFrame).coerceIn(0, group.totalFrame - 1))
                }
                mainHandler.post(playbackTick)
            }
        }
        findViewById<Button>(R.id.loopButton).setOnClickListener {
            loopEnabled = !loopEnabled
            (it as Button).text = if (loopEnabled) "循环开" else "循环关"
        }
        findViewById<Button>(R.id.speedButton).setOnClickListener {
            speedIndex = (speedIndex + 1) % speeds.size
            (it as Button).text = speeds[speedIndex].toString() + "x"
            if (playing) {
                mainHandler.removeCallbacks(playbackTick)
                mainHandler.post(playbackTick)
            }
        }
    }

    /** index is relative to the selected group; native decoding receives its absolute WIL frame index. */
    private fun requestFrame(offset: Int) {
        if (selectedComposition != null) { renderCompositionFrame(offset); return }
        val group = activeGroup ?: return
        val boundedOffset = offset.coerceIn(0, group.totalFrame - 1)
        currentFrameIndex = group.startFrame + boundedOffset
        val requested = currentFrameIndex
        val groupGeneration = groupLoadGeneration
        val requestGeneration = ++frameRequestGeneration
        ioExecutor.execute {
            val frame = runCatching {
                val cached = frameCache.acquireFrame(group.wilKey, requested)
                    ?: error("帧不在当前五组缓存窗口内或预加载失败：" + requested)
                try {
                    com.ybmir2.preview.resource.RgbaSpriteFrame(
                        cached.width, cached.height, cached.hotX, cached.hotY, cached.pixels
                    )
                } finally {
                    frameCache.releaseFrame(group.wilKey, requested)
                }
            }.onFailure {
                android.util.Log.w("Mir2Preview", "Cached frame " + requested + " skipped", it)
            }.getOrNull() ?: return@execute
            runOnUiThread {
                if (!isActivityDestroyed && groupGeneration == groupLoadGeneration &&
                    requestGeneration == frameRequestGeneration && requested == currentFrameIndex) {
                    glView?.showFrame(frame.width, frame.height, frame.rgba, frame.hotX, frame.hotY, group.layer)
                    findViewById<TextView>(R.id.frameInfoText).text =
                        "${group.name}  组帧：${boundedOffset}/${group.totalFrame - 1}  全局帧：${requested}  热点：${frame.hotX}, ${frame.hotY}  层：${group.layer}"
                }
            }
        }
    }
    companion object {
        private const val REQUEST_PICK_TREE = 4102
        private const val REQUEST_ALL_FILES_ACCESS = 4103
        private const val REQUEST_LEGACY_STORAGE = 4104
    }
}
