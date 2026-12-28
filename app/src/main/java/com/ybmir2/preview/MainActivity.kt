package com.ybmir2.preview

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import com.ybmir2.preview.asset.AssetCatalog
import com.ybmir2.preview.asset.FrameWindowCache
import com.ybmir2.preview.asset.WilFrameDecoder
import com.ybmir2.preview.asset.WixIndexParser
import com.ybmir2.preview.render.MirSceneView
import com.ybmir2.preview.playback.AnimationGroupCatalog
import com.ybmir2.preview.playback.AnimationGroupFrameCache
import com.ybmir2.preview.playback.AnimationGroupConfigParser
import com.ybmir2.preview.playback.AndroidPlaybackDriver
import com.ybmir2.preview.playback.PlaybackSettings
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var libraries: Spinner
    private lateinit var scene: MirSceneView
    private lateinit var frameSeek: SeekBar
    private lateinit var frameLabel: TextView
    private lateinit var animationGroupSpinner: Spinner
    private lateinit var groupFrameSeek: SeekBar
    private lateinit var catalog: AssetCatalog
    private val wixParser = WixIndexParser()
    private val wilDecoder = WilFrameDecoder()
    private val decodedFrames = FrameWindowCache<WilFrameDecoder.Frame>(
        radius = 2,
        maxWeight = MAX_DECODED_FRAME_CACHE_BYTES,
        weigher = { it.indices.size.toLong() }
    )
    private val mainHandler = Handler(Looper.getMainLooper())
    private val loadGeneration = AtomicInteger()
    // One decoder worker prevents playback ticks from spawning unbounded threads.
    // Only the newest pending frame is kept; a superseded decode is interrupted.
    private val frameDecodeExecutor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "mir2-frame-decoder").apply { isDaemon = true }
    }
    @Volatile private var pendingFrameDecode: Future<*>? = null
    @Volatile private var pendingLibraryOpen: Future<*>? = null
    private var libraryItems = emptyList<AssetCatalog.LibraryPair>()
    private var selectedLibrary: AssetCatalog.LibraryPair? = null
    @Volatile private var assetSession: com.ybmir2.preview.asset.AssetLibrarySession? = null
    private var frameRanges: List<WixIndexParser.EntryRange> = emptyList()
    private var currentFrame = -1
    private var changingSeekProgrammatically = false
    private var animationGroups: AnimationGroupCatalog? = null
    private var animationFrameCache: AnimationGroupFrameCache<WilFrameDecoder.Frame>? = null
    private var selectedAnimationGroup = -1
    // Spinner callbacks are delivered after setSelection(); remember a
    // playback-driven selection so it does not seek the playback clock back
    // to frame zero when auto-next advances into the next group.
    private var playbackDrivenSpinnerSelection: Int? = null
    private var playbackDriver: AndroidPlaybackDriver? = null
    private var playbackSettings = PlaybackSettings()
    private var lastRequestedPlaybackFrame = -1
    private var hasScannedAssets = false
    private var lastStorageAccess = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        catalog = AssetCatalog()
        buildUi()
        checkStorageAccess()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12, 12, 12, 12) }
        status = TextView(this).apply { text = "等待素材目录授权"; textSize = 14f }
        root.addView(status)
        scene = MirSceneView(this)
        root.addView(scene, LinearLayout.LayoutParams(-1, 0, 1f))
        libraries = Spinner(this)
        root.addView(libraries)
        libraries.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                val item = libraryItems.getOrNull(position) ?: return
                selectedLibrary = item
                playbackDrivenSpinnerSelection = null
                loadGeneration.incrementAndGet()
                pendingFrameDecode?.cancel(true)
                pendingFrameDecode = null
                pendingLibraryOpen?.cancel(true)
                pendingLibraryOpen = null
                playbackDriver?.close()
                playbackDriver = null
                // Retire cache and file handles on the decoder worker. Both close
                // operations can wait for an in-flight synchronized decode/cache acquire;
                // doing that wait on the UI thread can freeze library switching.
                val retiredCache = animationFrameCache
                val retiredSession = assetSession
                animationFrameCache = null
                assetSession = null
                retireAssetResources(retiredCache, retiredSession)
                // Clear after any active decode has finished: an older worker may
                // still insert its completed frame after the UI invalidates it.
                frameDecodeExecutor.execute { decodedFrames.clear() }
                frameRanges = emptyList()
                animationGroups = null
                selectedAnimationGroup = -1
                lastRequestedPlaybackFrame = -1
                if (::animationGroupSpinner.isInitialized) animationGroupSpinner.adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, emptyList<String>())
                if (::groupFrameSeek.isInitialized) { groupFrameSeek.max = 0; groupFrameSeek.progress = 0; groupFrameSeek.isEnabled = false }
                currentFrame = -1
                frameSeek.max = 0
                frameSeek.progress = 0
                if (item.format == AssetCatalog.WilSignature.WILI_UNSUPPORTED) {
                    status.text = "${item.name}: 检测到 WILI 签名，按规格拒绝解析。"
                    scene.clearFrame()
                    return
                }
                status.text = "${item.name}: 正在读取 WIX 索引…"
                val generation = loadGeneration.get()
                pendingLibraryOpen = frameDecodeExecutor.submit {
                    try {
                        val opened = com.ybmir2.preview.asset.AssetLibrarySession.open(
                            item.wil, item.wix, wixParser, wilDecoder
                        )
                        // A cancelled open may finish despite interruption. It must
                        // close its own handles before leaving the serialized worker.
                        if (generation != loadGeneration.get() || Thread.currentThread().isInterrupted) {
                            opened.close()
                            return@submit
                        }
                        val posted = try {
                            mainHandler.post {
                                if (generation != loadGeneration.get()) {
                                    // This session was never published to the Activity,
                                    // so no decoder can be holding its synchronized lock.
                                    opened.close()
                                    return@post
                                }
                                assetSession = opened
                                frameRanges = opened.ranges
                                frameSeek.max = frameRanges.lastIndex
                                frameSeek.progress = 0
                                loadFrame(0)
                            }
                        } catch (error: Exception) {
                            opened.close()
                            throw error
                        }
                        if (!posted) opened.close()
                    } catch (error: Exception) {
                        if (generation != loadGeneration.get() || Thread.currentThread().isInterrupted) {
                            return@submit
                        }
                        mainHandler.post {
                            if (generation != loadGeneration.get()) return@post
                            scene.clearFrame()
                            status.text = "${item.name}: 索引读取失败：${error.message ?: "文件格式错误"}"
                        }
                    }
                }
            }
        }

        frameLabel = TextView(this).apply { text = "帧索引：—"; gravity = Gravity.CENTER }
        root.addView(frameLabel)
        frameSeek = SeekBar(this).apply { max = 0; isEnabled = false }
        frameSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) loadFrame(progress)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        root.addView(frameSeek)
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        fun button(label: String, action: () -> Unit) = Button(this).apply { text = label; setOnClickListener { action() } }
        controls.addView(button("上一帧") { if (currentFrame > 0) loadFrame(currentFrame - 1) })
        controls.addView(button("下一帧") { if (currentFrame >= 0 && currentFrame < frameRanges.lastIndex) loadFrame(currentFrame + 1) })
        root.addView(controls)

        val importGroups = button("导入帧组配置") {
            if (assetSession == null) {
                status.text = "请先选择并成功打开一个 WIL/WIX 图库。"
            } else {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "text/*"
                }
                startActivityForResult(intent, ANIM_CONFIG_REQUEST)
            }
        }
        root.addView(importGroups)

        animationGroupSpinner = Spinner(this)
        animationGroupSpinner.adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, emptyList<String>())
        animationGroupSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                val groups = animationGroups ?: return
                if (position !in groups.groups.indices) return
                val drivenSelection = playbackDrivenSpinnerSelection
                playbackDrivenSpinnerSelection = null
                if (drivenSelection == position && selectedAnimationGroup == position) return
                selectedAnimationGroup = position
                val frames = groups.frameIndicesForGroup(position)
                lastRequestedPlaybackFrame = frames.first()
                playbackDriver?.seek(position, 0)
                groupFrameSeek.max = frames.lastIndex
                groupFrameSeek.progress = 0
                groupFrameSeek.isEnabled = true
                loadFrame(frames.first())
                status.text = "帧组 ${groups.groups[position].id}：${frames.size} 帧，单帧时长 ${groups.groups[position].frameDurationMs} ms，循环=${groups.groups[position].loop}。"
            }
        }
        root.addView(animationGroupSpinner)

        groupFrameSeek = SeekBar(this).apply { max = 0; isEnabled = false }
        groupFrameSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val groups = animationGroups ?: return
                val groupIndex = selectedAnimationGroup
                if (fromUser && groupIndex in groups.groups.indices) {
                    // Keep the driver's cursor aligned with the manually selected frame.
                    // seek() preserves the current playing state and resets frame timing.
                    val driver = playbackDriver
                    if (driver != null) {
                        driver.seek(groupIndex, progress)
                    } else {
                        loadFrame(groups.frameIndex(groupIndex, progress))
                    }
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        root.addView(groupFrameSeek)

        val groupNav = LinearLayout(this).apply { gravity = Gravity.CENTER }
        groupNav.addView(button("上一组") {
            if (selectedAnimationGroup > 0) animationGroupSpinner.setSelection(selectedAnimationGroup - 1)
        })
        groupNav.addView(button("下一组") {
            val count = animationGroups?.groups?.size ?: 0
            if (selectedAnimationGroup >= 0 && selectedAnimationGroup < count - 1) animationGroupSpinner.setSelection(selectedAnimationGroup + 1)
        })
        root.addView(groupNav)

        val playbackControls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        playbackControls.addView(button("播放") { if (playbackDriver == null) status.text = "请先导入帧组配置。" else playbackDriver?.start() })
        playbackControls.addView(button("暂停") { playbackDriver?.pause() })
        root.addView(playbackControls)

        val playbackOptions = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        val loopToggle = CheckBox(this).apply {
            text = "循环本组"
            isChecked = playbackSettings.loopCurrentGroup
            setOnCheckedChangeListener { _, checked ->
                playbackSettings = playbackSettings.copy(loopCurrentGroup = checked)
                playbackDriver?.updateSettings(playbackSettings)
            }
        }
        val nextToggle = CheckBox(this).apply {
            text = "自动下一组"
            isChecked = playbackSettings.autoNextGroup
            setOnCheckedChangeListener { _, checked ->
                playbackSettings = playbackSettings.copy(autoNextGroup = checked)
                playbackDriver?.updateSettings(playbackSettings)
            }
        }
        playbackOptions.addView(loopToggle)
        playbackOptions.addView(nextToggle)
        root.addView(playbackOptions)

        val speedLabel = TextView(this).apply { text = "播放速度：1.00×"; gravity = Gravity.CENTER }
        root.addView(speedLabel)
        val speedSeek = SeekBar(this).apply { max = 15; progress = 3 }
        speedSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val speed = 0.25f + progress * 0.25f
                speedLabel.text = "播放速度：%.2f×".format(speed)
                playbackSettings = playbackSettings.copy(speed = speed)
                playbackDriver?.updateSettings(playbackSettings)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        root.addView(speedSeek)

        root.addView(TextView(this).apply {
            text = "原始 WIL 索引浏览与显式帧组浏览分开；未导入真实配置前不会自动播放或猜测帧组。"
            textSize = 12f
        })
        setContentView(root)
    }

    private fun loadFrame(index: Int) {
        val item = selectedLibrary ?: return
        val session = assetSession ?: return
        val range = frameRanges.getOrNull(index) ?: return
        if (range.length < WilFrameDecoder.IMAGE_INFO_SIZE) {
            status.text = "帧索引 $index：条目为空或不足以容纳帧头。"
            return
        }
        if (range.length > WilFrameDecoder.MAX_FRAME_RECORD_BYTES) {
            status.text = "帧索引 $index：记录超过安全读取上限。"
            return
        }
        val generation = loadGeneration.incrementAndGet()
        val groupCatalog = animationGroups
        val groupIndex = selectedAnimationGroup
        val groupLocalIndex = if (groupCatalog != null && groupIndex in groupCatalog.groups.indices) {
            groupCatalog.frameIndicesForGroup(groupIndex).indexOf(index)
        } else -1
        val groupCache = animationFrameCache
        val usingGroupCache = groupCache != null && groupCatalog != null &&
            groupIndex in groupCatalog.groups.indices && groupLocalIndex >= 0
        val window = if (usingGroupCache) emptyList() else decodedFrames.moveTo(index, frameRanges.size)
        status.text = if (usingGroupCache) {
            "${item.name}: 正在读取帧组缓存（当前组及前后组预加载）…"
        } else "${item.name}: 正在读取帧索引 $index，并预加载邻近条目…"
        // Do not interrupt a decode that is already running: WIL reads can be slow,
        // and interrupting every playback tick can starve the renderer. With a single
        // worker, cancel(false) removes only the superseded queued request; the newest
        // request then runs immediately after the active decode finishes. Library
        // switches and Activity teardown still use cancel(true) to stop old sessions.
        pendingFrameDecode?.cancel(false)
        pendingFrameDecode = frameDecodeExecutor.submit {
            var bitmap: Bitmap? = null
            try {
                val palette = session.palette
                val frame = if (usingGroupCache && groupCache != null) {
                    // The cache owns decoded frame data only. A fresh Bitmap is
                    // created below for MirSceneView, which owns and recycles it.
                    groupCache.frame(groupIndex, groupLocalIndex)
                } else {
                    decodedFrames.get(index) ?: session.decodeFrame(index).also {
                        decodedFrames.put(index, it)
                    }
                }
                if (generation != loadGeneration.get() || Thread.currentThread().isInterrupted) return@submit

                // Keep the active five-entry source-index window warm. These are
                // raw WIX entries, not asserted animation groups.
                for (neighbor in window) {
                    if (neighbor == index || generation != loadGeneration.get() || Thread.currentThread().isInterrupted) continue
                    if (decodedFrames.get(neighbor) != null) continue
                    try {
                        decodedFrames.put(neighbor, session.decodeFrame(neighbor))
                    } catch (_: Exception) {
                        // A malformed neighbor must not prevent the selected frame from displaying.
                    }
                }
                val colors = wilDecoder.toArgb(frame, palette)
                val readyBitmap = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
                bitmap = readyBitmap
                readyBitmap.setPixels(colors, 0, frame.width, 0, 0, frame.width, frame.height)
                val posted = try {
                    mainHandler.post {
                        if (generation != loadGeneration.get()) {
                            if (!readyBitmap.isRecycled) readyBitmap.recycle()
                            return@post
                        }
                        var transferredToScene = false
                        try {
                            scene.showFrame(readyBitmap, frame.hotX, frame.hotY, index)
                            transferredToScene = true
                            currentFrame = index
                            frameSeek.progress = index
                            frameSeek.isEnabled = true
                            frameLabel.text = "帧索引：$index / ${frameRanges.lastIndex}"
                            status.text = if (usingGroupCache && groupCache != null) {
                                "${item.name}: 已显示帧组索引 $index（${frame.width}×${frame.height}），五组缓存窗口 ${groupCache.cachedGroups().sorted()}。"
                            } else {
                                "${item.name}: 已显示索引 $index（${frame.width}×${frame.height}），邻近原始索引缓存窗口 ${window.first()}–${window.last()}。动画帧组映射仍待核验。"
                            }
                        } finally {
                            // Ownership transfers only after the scene accepts the bitmap.
                            if (!transferredToScene && !readyBitmap.isRecycled) readyBitmap.recycle()
                        }
                    }
                } catch (error: Exception) {
                    if (!readyBitmap.isRecycled) readyBitmap.recycle()
                    throw error
                }
                bitmap = null
                if (!posted && !readyBitmap.isRecycled) readyBitmap.recycle()
            } catch (error: Exception) {
                bitmap?.recycle()
                mainHandler.post {
                    if (generation != loadGeneration.get()) return@post
                    scene.clearFrame()
                    status.text = "${item.name} 帧索引 $index 解码失败：${error.message ?: "文件格式错误"}"
                }
            }
        }
    }


    @Deprecated("Use Activity Result APIs when the app UI is migrated")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != ANIM_CONFIG_REQUEST || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        // Validate the candidate before touching the currently active player/cache.
        // A bad URI, unreadable file, or invalid config must leave the previous config usable.
        val parsed = try {
            val configText = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                val buffer = CharArray(8192)
                val text = StringBuilder()
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    require(text.length + count <= AnimationGroupConfigParser.MAX_CONFIG_CHARS) {
                        "帧组配置超过 1 MiB 安全上限。"
                    }
                    text.append(buffer, 0, count)
                }
                text.toString()
            } ?: error("无法读取所选配置文件")
            AnimationGroupConfigParser.parse(configText, frameRanges.size)
        } catch (error: Exception) {
            status.text = "帧组配置导入失败：${error.message ?: "格式错误"}"
            return
        }
        try {
            playbackDrivenSpinnerSelection = null
            // The animation cache receives the same 32 MiB allowance; drop the
            // previous raw-index browsing window so both caches cannot each retain 32 MiB.
            loadGeneration.incrementAndGet()
            pendingFrameDecode?.cancel(true)
            pendingFrameDecode = null
            playbackDriver?.close()
            playbackDriver = null
            // Cache close may wait for an in-flight frame acquisition. Retire it
            // behind the active decoder task instead of blocking the UI callback.
            val retiredCache = animationFrameCache
            animationFrameCache = null
            retireAssetResources(retiredCache, null)
            // Serialize cache clearing behind any in-flight decode so a stale
            // worker cannot repopulate the 32 MiB raw-frame cache after it is cleared.
            frameDecodeExecutor.execute { decodedFrames.clear() }
            val sessionForGroups = assetSession ?: error("Asset library session is unavailable")
            animationFrameCache = AnimationGroupFrameCache(
                catalog = parsed,
                acquireFrame = { frameIndex ->
                    if (Thread.currentThread().isInterrupted) throw InterruptedException("Frame preload cancelled")
                    sessionForGroups.decodeFrame(frameIndex)
                },
                releaseFrame = { /* Frame index arrays are GC-managed; Bitmap ownership stays with the view. */ },
                maxCachedWeightBytes = MAX_DECODED_FRAME_CACHE_BYTES,
                // Align with the ordinary cache's 32 MiB budget using RGBA-equivalent
                // payload size, even though WIL frames are retained as 8-bit indices.
                frameWeightBytes = { frame ->
                    frame.width.toLong() * frame.height.toLong() * 4L
                }
            )
            animationGroups = parsed
            selectedAnimationGroup = -1
            lastRequestedPlaybackFrame = -1
            playbackDriver = AndroidPlaybackDriver(parsed, { cursor ->
                if (cursor.groupIndex in parsed.groups.indices) {
                    if (selectedAnimationGroup != cursor.groupIndex) {
                        selectedAnimationGroup = cursor.groupIndex
                        groupFrameSeek.max = parsed.frameIndicesForGroup(cursor.groupIndex).lastIndex
                        groupFrameSeek.isEnabled = true
                        playbackDrivenSpinnerSelection = cursor.groupIndex
                        animationGroupSpinner.setSelection(cursor.groupIndex)
                    }
                    val frameIndex = parsed.frameIndex(cursor.groupIndex, cursor.frameIndex)
                    if (lastRequestedPlaybackFrame != frameIndex) {
                        lastRequestedPlaybackFrame = frameIndex
                        groupFrameSeek.progress = cursor.frameIndex
                        loadFrame(frameIndex)
                    }
                    if (!cursor.isPlaying) status.text = "帧组播放结束。"
                }
            }, playbackSettings)
            animationGroupSpinner.adapter = ArrayAdapter(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                parsed.groups.mapIndexed { index, group ->
                    "${index + 1}. ${group.id}（${group.frameIndices.size} 帧）"
                }
            )
            animationGroupSpinner.setSelection(0)
            status.text = "已导入 ${parsed.groups.size} 个显式帧组。帧组顺序、时长和循环标记均来自配置文件。"
        } catch (error: Exception) {
            playbackDriver?.close()
            playbackDriver = null
            val failedCache = animationFrameCache
            animationFrameCache = null
            retireAssetResources(failedCache, null)
            animationGroups = null
            selectedAnimationGroup = -1
            playbackDrivenSpinnerSelection = null
            lastRequestedPlaybackFrame = -1
            animationGroupSpinner.adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, emptyList<String>())
            groupFrameSeek.isEnabled = false
            status.text = "帧组配置导入失败：${error.message ?: "格式错误"}"
        }
    }

    private fun retireAssetResources(
        cache: AnimationGroupFrameCache<WilFrameDecoder.Frame>?,
        session: com.ybmir2.preview.asset.AssetLibrarySession?
    ) {
        if (cache == null && session == null) return
        frameDecodeExecutor.execute {
            try {
                cache?.close()
            } finally {
                session?.close()
            }
        }
    }

    private fun checkStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
            status.text = "请允许访问所有文件，以扫描 /storage/emulated/0/mir2/Data/"
            try { startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))) }
            catch (_: Exception) { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        } else if (Build.VERSION.SDK_INT <= 32 &&
            checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), STORAGE_REQUEST)
        } else scanAssets()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == STORAGE_REQUEST) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) scanAssets()
            else status.text = "未授予存储权限，无法扫描本地素材。"
        }
    }

    override fun onDestroy() {
        loadGeneration.incrementAndGet()
        pendingFrameDecode?.cancel(true)
        pendingFrameDecode = null
        pendingLibraryOpen?.cancel(true)
        pendingLibraryOpen = null
        playbackDriver?.close()
        playbackDriver = null
        val retiredCache = animationFrameCache
        val retiredSession = assetSession
        animationFrameCache = null
        assetSession = null
        // Queue cleanup behind any active decode, then shut down gracefully so
        // the queued close is not discarded by shutdownNow().
        retireAssetResources(retiredCache, retiredSession)
        frameDecodeExecutor.shutdown()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (!::status.isInitialized) return
        val access = hasStorageAccess()
        if (access && (!lastStorageAccess || !hasScannedAssets)) scanAssets()
        lastStorageAccess = access
    }

    private fun hasStorageAccess() = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun scanAssets() {
        libraryItems = catalog.scan()
        hasScannedAssets = true
        lastStorageAccess = hasStorageAccess()
        libraries.adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, libraryItems)
        status.text = if (libraryItems.isEmpty())
            "未发现配对 WIL/WIX。请将素材放入 /storage/emulated/0/mir2/Data/。"
        else "发现 ${libraryItems.size} 组配对图库。请选择图库检查帧索引。"
    }

    companion object {
        private const val STORAGE_REQUEST = 41
        private const val ANIM_CONFIG_REQUEST = 42
        private const val MAX_DECODED_FRAME_CACHE_BYTES = 32L * 1024L * 1024L
    }
}
