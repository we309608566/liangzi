package com.ybmir2.preview

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.ybmir2.preview.jni.NativeSpriteBridge
import com.ybmir2.preview.logic.SafAssetFileManager
import com.ybmir2.preview.ui.PreviewGLView
import com.ybmir2.preview.resource.IndexedFrameConverter
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var assets: SafAssetFileManager
    private lateinit var statusText: TextView
    private var glView: PreviewGLView? = null
    private val ioExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var refreshGeneration = 0
    private var isActivityDestroyed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        glView = findViewById(R.id.glView)
        assets = SafAssetFileManager(this)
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
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
    }

    override fun onPause() {
        glView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        isActivityDestroyed = true
        refreshGeneration++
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
            val status = when {
                savedTree == null -> "请先选择包含 WIL/WIX 的素材目录。"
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
                    val frameCountsByWil = wixResults.mapNotNull { (name, verified, _) ->
                        verified?.let { name.lowercase(java.util.Locale.ROOT) to it.entryCount }
                    }.toMap()
                    val decodedPreview = firstVerified?.let { (wilName, verification, _) ->
                        runCatching {
                            val info = requireNotNull(verification)
                            val descriptor = assets.openWilFileDescriptor(wilName)
                                ?: error(assets.lastOpenError ?: "WIL descriptor unavailable")
                            val opened = descriptor.use {
                                NativeSpriteBridge.nativeOpenWilFd(it.fd, info.wilLength, info.rawOffsets)
                            }
                            check(opened) { "Native WIL header/frame validation failed" }
                            val indexed = NativeSpriteBridge.nativeDecodeIndexedFrame(0)
                                ?: error("first WIL frame record is invalid")
                            val palette = NativeSpriteBridge.nativePaletteBgra()
                                ?: error("embedded WIL palette unavailable")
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
                    val catalogStatus = when {
                        catalog.usedExternalCsv ->
                            "\n分组目录：已加载用户提供的 anim_group.csv，共 ${catalog.groups.size} 组。"
                        catalog.warning != null ->
                            "\n分组目录：${catalog.warning}；当前生成 ${catalog.groups.size} 个连续帧预览组（非原版动作映射）。"
                        else ->
                            "\n分组目录：生成 ${catalog.groups.size} 个连续帧预览组（非原版动作映射）。"
                    } + if (csvReadError != null) "\nCSV读取错误：$csvReadError" else ""
                    val frameStatus = decodedPreview?.let {
                        "\n真实首帧解码：" + it.width + "×" + it.height + "，hotX=" + it.hotX + "，hotY=" + it.hotY + "。"
                    } ?: "\n真实首帧解码未成功： " + (assets.lastOpenError ?: "无可用的有效 WIL/WIX 配对")
                    val indexStatus = "\nWIX 索引校验：$indexSummary $indexDetail$frameStatus$catalogStatus"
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
            val displayFrame = if (scanError == null && files.isNotEmpty()) {
                files.asSequence().filter { it.hasWixIndex }.mapNotNull { asset ->
                    val info = assets.verifyWixIndex(asset.wilName) ?: return@mapNotNull null
                    runCatching {
                        val descriptor = assets.openWilFileDescriptor(asset.wilName)
                            ?: error(assets.lastOpenError ?: "WIL descriptor unavailable")
                        val opened = descriptor.use {
                            NativeSpriteBridge.nativeOpenWilFd(it.fd, info.wilLength, info.rawOffsets)
                        }
                        check(opened)
                        val raw = NativeSpriteBridge.nativeDecodeIndexedFrame(0) ?: error("frame zero invalid")
                        val palette = NativeSpriteBridge.nativePaletteBgra() ?: error("palette unavailable")
                        IndexedFrameConverter.toRgba(raw, palette)
                    }.getOrNull()
                }.firstOrNull()
            } else null
            runOnUiThread {
                if (!isActivityDestroyed && generation == refreshGeneration) {
                    statusText.text = result
                    displayFrame?.let { glView?.showFrame(it.width, it.height, it.rgba) }
                }
            }
        }
    }

    companion object { private const val REQUEST_PICK_TREE = 4102 }
}
