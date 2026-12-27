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
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var libraries: Spinner
    private lateinit var scene: MirSceneView
    private lateinit var frameSeek: SeekBar
    private lateinit var frameLabel: TextView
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
    private var libraryItems = emptyList<AssetCatalog.LibraryPair>()
    private var selectedLibrary: AssetCatalog.LibraryPair? = null
    private var frameRanges: List<WixIndexParser.EntryRange> = emptyList()
    private var currentFrame = -1
    private var changingSeekProgrammatically = false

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
                loadGeneration.incrementAndGet()
                frameRanges = emptyList()
                decodedFrames.clear()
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
                Thread {
                    try {
                        val index = wixParser.parseFiles(item.wix, item.wil)
                        val ranges = index.entryRanges(item.wil.length())
                        require(ranges.isNotEmpty()) { "WIX索引没有帧条目" }
                        mainHandler.post {
                            if (generation != loadGeneration.get()) return@post
                            frameRanges = ranges
                            frameSeek.max = ranges.lastIndex
                            frameSeek.progress = 0
                            loadFrame(0)
                        }
                    } catch (error: Exception) {
                        mainHandler.post {
                            if (generation != loadGeneration.get()) return@post
                            scene.clearFrame()
                            status.text = "${item.name}: 索引读取失败：${error.message ?: "文件格式错误"}"
                        }
                    }
                }.start()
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
        root.addView(TextView(this).apply {
            text = "当前为原始 WIL 索引逐帧检查；动画帧组映射未核实，自动播放暂不启用。"
            textSize = 12f
        })
        setContentView(root)
    }

    private fun loadFrame(index: Int) {
        val item = selectedLibrary ?: return
        val range = frameRanges.getOrNull(index) ?: return
        if (range.length < WilFrameDecoder.IMAGE_INFO_SIZE) {
            status.text = "帧索引 $index：条目为空或不足以容纳帧头。"
            return
        }
        if (range.length > MAX_FRAME_RECORD_BYTES) {
            status.text = "帧索引 $index：记录超过安全读取上限。"
            return
        }
        val generation = loadGeneration.incrementAndGet()
        val window = decodedFrames.moveTo(index, frameRanges.size)
        status.text = "${item.name}: 正在读取帧索引 $index，并预加载邻近条目…"
        Thread {
            var bitmap: Bitmap? = null
            try {
                val prefix = ByteArray(WilFrameDecoder.MODERN_HEADER_SIZE + WilFrameDecoder.PALETTE_BYTES)
                val palette: List<WilFrameDecoder.PaletteColor>
                val frame: WilFrameDecoder.Frame
                RandomAccessFile(item.wil, "r").use { file ->
                    require(file.length() >= prefix.size) { "WIL头部或调色板不完整" }
                    file.seek(0)
                    file.readFully(prefix)
                    val header = wilDecoder.parseHeader(prefix)
                    palette = wilDecoder.parsePalette(prefix, header)
                    require(index < header.imageCount || header.imageCount == 0) {
                        "WIX索引项数超过WIL头部图像数"
                    }
                    frame = decodedFrames.get(index) ?: decodeFrameAt(file, range).also {
                        decodedFrames.put(index, it)
                    }

                    // Keep the active five-entry source-index window warm. These are
                    // raw WIX entries, not asserted animation groups.
                    for (neighbor in window) {
                        if (neighbor == index || generation != loadGeneration.get()) continue
                        if (decodedFrames.get(neighbor) != null) continue
                        val neighborRange = frameRanges[neighbor]
                        if (neighborRange.length < WilFrameDecoder.IMAGE_INFO_SIZE ||
                            neighborRange.length > MAX_FRAME_RECORD_BYTES) continue
                        try {
                            decodedFrames.put(neighbor, decodeFrameAt(file, neighborRange))
                        } catch (_: Exception) {
                            // A malformed neighbor must not prevent the selected frame from displaying.
                        }
                    }
                }
                val rgba = wilDecoder.toRgba(frame, palette)
                val colors = IntArray(frame.width * frame.height) { p ->
                    val o = p * 4
                    ((rgba[o + 3].toInt() and 0xff) shl 24) or
                        ((rgba[o].toInt() and 0xff) shl 16) or
                        ((rgba[o + 1].toInt() and 0xff) shl 8) or
                        (rgba[o + 2].toInt() and 0xff)
                }
                bitmap = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
                bitmap!!.setPixels(colors, 0, frame.width, 0, 0, frame.width, frame.height)
                mainHandler.post {
                    if (generation != loadGeneration.get()) {
                        bitmap?.recycle()
                        return@post
                    }
                    scene.showFrame(bitmap!!, frame.hotX, frame.hotY, index)
                    currentFrame = index
                    frameSeek.progress = index
                    frameSeek.isEnabled = true
                    frameLabel.text = "帧索引：$index / ${frameRanges.lastIndex}"
                    status.text = "${item.name}: 已显示索引 $index（${frame.width}×${frame.height}），邻近原始索引缓存窗口 ${window.first}–${window.last}。动画帧组映射仍待核验。"
                    bitmap = null
                }
            } catch (error: Exception) {
                bitmap?.recycle()
                mainHandler.post {
                    if (generation != loadGeneration.get()) return@post
                    scene.clearFrame()
                    status.text = "${item.name} 帧索引 $index 解码失败：${error.message ?: "文件格式错误"}"
                }
            }
        }.start()
    }

    private fun decodeFrameAt(
        file: RandomAccessFile,
        range: WixIndexParser.EntryRange
    ): WilFrameDecoder.Frame {
        require(range.length >= WilFrameDecoder.IMAGE_INFO_SIZE) { "WIL image record header is truncated" }
        require(range.length <= MAX_FRAME_RECORD_BYTES) { "Frame record exceeds safe read limit" }
        val bytes = ByteArray(range.length.toInt())
        file.seek(range.start)
        file.readFully(bytes)
        return wilDecoder.decodeEntry(bytes)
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

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && hasStorageAccess()) scanAssets()
    }

    private fun hasStorageAccess() = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun scanAssets() {
        libraryItems = catalog.scan()
        libraries.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, libraryItems)
        status.text = if (libraryItems.isEmpty())
            "未发现配对 WIL/WIX。请将素材放入 /storage/emulated/0/mir2/Data/。"
        else "发现 ${libraryItems.size} 组配对图库。请选择图库检查帧索引。"
    }

    companion object {
        private const val STORAGE_REQUEST = 41
        private const val MAX_FRAME_RECORD_BYTES = 64L * 1024L * 1024L
        private const val MAX_DECODED_FRAME_CACHE_BYTES = 32L * 1024L * 1024L
    }
}
