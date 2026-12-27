package com.ybmir2.preview

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import com.ybmir2.preview.asset.AssetCatalog
import com.ybmir2.preview.asset.WixIndexParser
import com.ybmir2.preview.render.MirSceneView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var libraries: Spinner
    private lateinit var catalog: AssetCatalog
    private val wixParser = WixIndexParser()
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
        root.addView(MirSceneView(this), LinearLayout.LayoutParams(-1, 0, 1f))
        libraries = Spinner(this)
        root.addView(libraries)
        libraries.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                val item = libraryItems.getOrNull(position) ?: return
                if (item.format == AssetCatalog.WilSignature.WILI_UNSUPPORTED) {
                    status.text = "${item.name}: 检测到 WILI 签名，按规格拒绝解析。"
                    return
                }
                status.text = try {
                    val index = wixParser.parseFiles(item.wix, item.wil)
                    val emptyEntries = index.entryRanges(item.wil.length()).count { it.length == 0L }
                    "${item.name}: WIX 索引读取成功，${index.offsets.size} 项；空范围 ${emptyEntries} 项。帧记录解码尚未接入。"
                } catch (error: Exception) {
                    "${item.name}: WIX 无法解析：${error.message ?: "格式或文件错误"}"
                }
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
        else "发现 ${libraryItems.size} 组配对图库。请选择图库读取 WIX 索引。"
    }

    companion object { private const val STORAGE_REQUEST = 41 }
}
