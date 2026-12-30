package com.ybmir2.preview

import android.app.Activity
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.ybmir2.preview.index.AnimGroup
import com.ybmir2.preview.index.AnimIndexLoader
import com.ybmir2.preview.index.NativeDecoder
import java.io.File

class MainActivity : Activity() {
    private val dataRoot = File("/storage/emulated/0/mir2/Data")
    private val groups = mutableListOf<AnimGroup>()
    private val indexLoader = AnimIndexLoader()
    private lateinit var preview: PreviewView
    private lateinit var status: TextView
    private lateinit var listPanel: LinearLayout
    private var selected = -1
    private var speed = 1f
    private var loop = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        checkPermissionAndLoad()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && hasStorageAccess()) loadIndex()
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
        preview = PreviewView(this)
        root.addView(preview, LinearLayout.LayoutParams(-1, 0, 3f))
        status = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 13f
            text = "正在初始化"
            setPadding(4, 8, 4, 8)
        }
        root.addView(status)
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER }
        fun button(label: String, action: () -> Unit) {
            controls.addView(Button(this@MainActivity).apply {
                text = label
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        button("上一个") { select(selected - 1) }
        button("播放/暂停") { preview.togglePlayback() }
        button("循环") { loop = !loop; preview.loop = loop; updateStatus() }
        button("倍速") { speed = if (speed >= 2f) 0.5f else speed + 0.5f; preview.speed = speed; updateStatus() }
        button("下一个") { select(selected + 1) }
        root.addView(controls)
        listPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = android.widget.ScrollView(this).apply { addView(listPanel) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 2f))
        setContentView(root)
    }

    private fun loadIndex() {
        if (!dataRoot.isDirectory) {
            status.text = "未找到素材目录：${dataRoot.path}"
            return
        }
        val scanned = dataRoot.listFiles()?.filter {
            it.isFile && it.extension.equals("wil", true)
        }.orEmpty()
        val paired = scanned.count { File(it.parentFile, it.nameWithoutExtension + ".wix").isFile ||
            File(it.parentFile, it.nameWithoutExtension + ".WIX").isFile }
        groups.clear()
        val mappingsLoaded = indexLoader.loadMapping(dataRoot.path)
        groups += indexLoader.loadAllGroups(dataRoot)
        listPanel.removeAllViews()
        groups.forEachIndexed { index, group ->
            listPanel.addView(TextView(this).apply {
                text = "${group.name}  [${group.type}]  ${group.comment}"
                textSize = 16f; setTextColor(Color.WHITE); setPadding(12, 14, 12, 14)
                setOnClickListener { select(index) }
            })
        }
        status.text = "扫描到 ${scanned.size} 个 WIL（其中 ${paired} 个有 WIX 配对）；配置组 ${groups.size} 个；Effect/Appr 映射表：${if (mappingsLoaded) "已加载" else "缺失或未完整加载"}。当前尚未启用真实帧解码。"
        if (groups.isNotEmpty()) select(0)
    }

    private fun select(index: Int) {
        if (index !in groups.indices) return
        selected = index
        val group = groups[index]
        preview.group = group
        preview.invalidate()
        updateStatus()
    }

    private fun updateStatus() {
        val group = groups.getOrNull(selected)
        status.text = if (group == null) "请将配置 CSV 放入 preview_config" else
            "${group.name} · ${group.frameCount} 帧 · ${speed}x · ${if (loop) "循环" else "单次"} · ${group.blendMode}；当前版本尚未解码真实帧"
    }

    private class PreviewView(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var group: AnimGroup? = null
        var speed = 1f
        var loop = true
        private var playing = true

        fun togglePlayback() { playing = !playing; invalidate() }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(Color.rgb(34, 38, 46))
            val cell = 32f
            paint.color = Color.rgb(43, 48, 58)
            for (y in 0..(height / cell).toInt()) for (x in 0..(width / cell).toInt()) {
                if ((x + y) % 2 == 0) canvas.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, paint)
            }
            paint.color = Color.WHITE; paint.textAlign = Paint.Align.CENTER; paint.textSize = 18f
            canvas.drawText(group?.comment?.takeIf { it.isNotBlank() } ?: group?.name ?: "Mir2 素材帧组预览", width / 2f, height / 2f, paint)
            paint.textSize = 12f
            canvas.drawText("预览画布已就绪 · 等待经验证的 WIL/WIX 帧解码器", width / 2f, height / 2f + 28f, paint)
        }
    }
}
