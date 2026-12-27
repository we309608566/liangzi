package com.ybmir2.preview

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.TextView
import com.ybmir2.preview.asset.AssetCatalog
import com.ybmir2.preview.render.MirSceneView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var scene: MirSceneView
    private lateinit var catalog: AssetCatalog

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        catalog = AssetCatalog()
        buildUi()
        checkStorageAccess()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 12, 12, 12)
        }
        status = TextView(this).apply { text = "等待素材目录授权"; textSize = 14f }
        scene = MirSceneView(this)
        root.addView(status)
        root.addView(scene, LinearLayout.LayoutParams(-1, 0, 1f))

        val libraries = Spinner(this)
        libraries.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("扫描 Data 目录后选择图库"))
        root.addView(libraries)
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        fun button(label: String, action: () -> Unit) = Button(this).apply { text = label; setOnClickListener { action() } }
        controls.addView(button("上一组") { status.text = "尚未加载已核验帧组" })
        controls.addView(button("播放/暂停") { status.text = "播放控制将在帧组播放器阶段接入" })
        controls.addView(button("下一组") { status.text = "尚未加载已核验帧组" })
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
            status.text = "需要允许此应用访问所有文件，授权后扫描 /storage/emulated/0/mir2/Data/"
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else scanAssets()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && hasStorageAccess()) scanAssets()
    }

    private fun hasStorageAccess(): Boolean = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager() else true

    private fun scanAssets() {
        val result = catalog.scan()
        status.text = if (result.isEmpty()) {
            "未发现配对 WIL/WIX。请将十周年素材放入 /storage/emulated/0/mir2/Data/。WILI 当前明确不支持。"
        } else {
            "发现 ${result.size} 组 WIL/WIX 文件。解码器与帧组映射尚在重建阶段。"
        }
    }
}
