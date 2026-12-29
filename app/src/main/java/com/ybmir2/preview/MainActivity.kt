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
                else -> "发现 ${files.size} 个 WIL 文件，其中 ${paired} 个有同名 WIX 索引，${missingIndex} 个缺少 WIX。帧组映射尚未核验，暂不生成虚假动画组。"
            }
            val ioStatus = when {
                scanError != null || files.isEmpty() -> ""
                else -> {
                    val first = files.first()
                    val readability = if (assets.probeAssetReadable(first.wilName)) {
                        "\\n文件流检查：${first.wilName} 可打开并读取首字节（仅验证 I/O）。"
                    } else {
                        "\\n文件流检查失败：${assets.lastOpenError ?: "未知错误"}"
                    }
                    val indexStatus = if (!first.hasWixIndex) {
                        "\\nWIX 索引校验：无同名 WIX 文件。"
                    } else {
                        val verified = assets.verifyWixIndex(first.wilName)
                        if (verified != null) {
                            "\\nWIX 索引校验通过：${verified.entryCount} 个原始偏移，WIL 长度 ${verified.wilLength} 字节；未解码 WIL 帧记录。"
                        } else {
                            "\\nWIX 索引校验失败：${assets.lastOpenError ?: "未知错误"}"
                        }
                    }
                    readability + indexStatus
                }
            }
            val sampleList = files.take(8).joinToString("\n") { asset ->
                "• ${asset.wilName}" + if (asset.hasWixIndex) "" else "（缺少同名 WIX）"
            }
            val remainder = (files.size - 8).coerceAtLeast(0)
            val listing = if (sampleList.isEmpty()) "" else "\n文件示例：\n$sampleList" +
                if (remainder > 0) "\n……另有 $remainder 个文件" else ""
            val result = "Native: $native\n目录：$location\n$status$ioStatus$listing\n解析器与渲染器仍为存根，尚未播放真实帧。"
            runOnUiThread {
                if (!isActivityDestroyed && generation == refreshGeneration) {
                    statusText.text = result
                }
            }
        }
    }

    companion object { private const val REQUEST_PICK_TREE = 4102 }
}
