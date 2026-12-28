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

class MainActivity : AppCompatActivity() {
    private lateinit var assets: SafAssetFileManager
    private lateinit var statusText: TextView
    private var glView: PreviewGLView? = null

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

    private fun refreshStatus() {
        val native = runCatching { NativeSpriteBridge.nativeVersion() }.getOrDefault(-1)
        val files = assets.listWilAssets()
        val paired = files.count { it.hasWixIndex }
        val missingIndex = files.size - paired
        val status = when {
            assets.savedTree() == null -> "请先选择包含 WIL/WIX 的素材目录。"
            assets.lastScanError != null -> "读取素材目录失败：${assets.lastScanError}"
            files.isEmpty() -> "已授权目录，但未发现 WIL 文件。请确认选择的是素材目录本身。"
            else -> "发现 ${files.size} 个 WIL 文件，其中 ${paired} 个有同名 WIX 索引，${missingIndex} 个缺少 WIX。帧组映射尚未核验，暂不生成虚假动画组。"
        }
        val ioStatus = when {
            assets.lastScanError != null || files.isEmpty() -> ""
            assets.probeAssetReadable(files.first().wilName) ->
                "\n文件流检查：${files.first().wilName} 可打开并读取首字节（仅验证 I/O，不代表格式解析成功）。"
            else -> "\n文件流检查失败：${assets.lastOpenError ?: "未知错误"}"
        }
        val sampleList = files.take(8).joinToString("\n") { asset ->
            "• ${asset.wilName}" + if (asset.hasWixIndex) "" else "（缺少同名 WIX）"
        }
        val remainder = (files.size - 8).coerceAtLeast(0)
        val listing = if (sampleList.isEmpty()) "" else "\n文件示例：\n$sampleList" +
            if (remainder > 0) "\n……另有 $remainder 个文件" else ""
        statusText.text = "Native: $native\n目录：${assets.displayLocation()}\n$status$ioStatus$listing\n解析器与渲染器仍为存根，尚未播放真实帧。"
    }

    companion object { private const val REQUEST_PICK_TREE = 4102 }
}
