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
import com.ybmir2.preview.asset.WilFrameDecoder
import com.ybmir2.preview.asset.WixIndexParser
import com.ybmir2.preview.render.MirSceneView
import java.io.RandomAccessFile

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var libraries: Spinner
    private lateinit var scene: MirSceneView
    private lateinit var catalog: AssetCatalog
    private val wixParser = WixIndexParser()
    private val wilDecoder = WilFrameDecoder()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var libraryItems = emptyList<AssetCatalog.LibraryPair>()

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
                if (item.format == AssetCatalog.WilSignature.WILI_UNSUPPORTED) {
                    status.text = "${item.name}: 检测到 WILI 签名，按规格拒绝解析。"
                    scene.clearFrame()
                    return
                }
                status.text = "${item.name}: 正在读取索引和首个可解码帧…"
                Thread {
                    try {
                        val index = wixParser.parseFiles(item.wix, item.wil)
                        val ranges = index.entryRanges(item.wil.length())
                        val frameIndex = ranges.indexOfFirst { it.length >= WilFrameDecoder.IMAGE_INFO_SIZE }
                        require(frameIndex >= 0) { "索引中没有可用帧记录" }
                        val frameRange = ranges[frameIndex]
                        require(frameRange.length <= MAX_FRAME_RECORD_BYTES) { "帧记录超过安全读取上限" }
                        val prefix = ByteArray(WilFrameDecoder.MODERN_HEADER_SIZE + WilFrameDecoder.PALETTE_BYTES)
                        val frameBytes = ByteArray(frameRange.length.toInt())
                        val header: WilFrameDecoder.Header
                        val palette: List<WilFrameDecoder.PaletteColor>
                        RandomAccessFile(item.wil, "r").use { file ->
                            require(file.length() >= prefix.size) { "WIL头部或调色板不完整" }
                            file.seek(0); file.readFully(prefix)
                            header = wilDecoder.parseHeader(prefix)
                            palette = wilDecoder.parsePalette(prefix, header)
                            file.seek(frameRange.start); file.readFully(frameBytes)
                        }
                        require(frameIndex < header.imageCount || header.imageCount == 0) {
                            "WIX索引项数与WIL头部图像数不一致"
                        }
                        val frame = wilDecoder.decodeEntry(frameBytes)
                        val rgba = wilDecoder.toRgba(frame, palette)
                        val colors = IntArray(frame.width * frame.height) { p ->
                            val o = p * 4
                            ((rgba[o + 3].toInt() and 0xff) shl 24) or
                                ((rgba[o].toInt() and 0xff) shl 16) or
                                ((rgba[o + 1].toInt() and 0xff) shl 8) or
                                (rgba[o + 2].toInt() and 0xff)
                        }
                        val bitmap = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
                        bitmap.setPixels(colors, 0, frame.width, 0, 0, frame.width, frame.height)
                        mainHandler.post {
                            scene.showFrame(bitmap, frame.hotX, frame.hotY, frameIndex)
                            status.text = "${item.name}: WIX ${index.offsets.size}项；已解码帧索引 ${frameIndex}（${frame.width}×${frame.height}），热点(${frame.hotX},${frame.hotY})。当前仅显示首个可读帧，帧组映射待核验。"
                        }
                    } catch (error: Exception) {
                        mainHandler.post {
                            scene.clearFrame()
                            status.text = "${item.name}: 读取/解码失败：${error.message ?: "文件格式错误"}"
                        }
                    }
                }.start()
            }
        }
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        fun button(label: String, action: () -> Unit) = Button(this).apply { text = label; setOnClickListener { action() } }
        controls.addView(button("上一组") { status.text = "帧组播放器尚未接入" })
        controls.addView(button("播放/暂停") { status.text = "帧组播放器尚未接入" })
        controls.addView(button("下一组") { status.text = "帧组播放器尚未接入" })
        root.addView(controls)
        val speed = Spinner(this)
        speed.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("0.25x", "0.5x", "1.0x", "2.0x", "4.0x"))
        speed.setSelection(2)
        root.addView(speed)
        root.addView(SeekBar(this).apply { max = 0; isEnabled = false })
        root.addView(CheckBox(this).apply { text = "单组循环"; isEnabled = false })
        root.addView(CheckBox(this).apply { text = "播放结束自动切换下一组"; isEnabled = false })
        setContentView(root)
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
        else "发现 ${libraryItems.size} 组配对图库。请选择图库读取首个可读帧。"
    }

    companion object {
        private const val STORAGE_REQUEST = 41
        private const val MAX_FRAME_RECORD_BYTES = 64L * 1024L * 1024L
    }
}
