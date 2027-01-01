package com.mir2.preview

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.Locale

class MainActivity : Activity() {
    private data class LibraryPair(val name: String, val wil: File, val wix: File)

    private lateinit var status: TextView
    private lateinit var selector: Spinner
    private lateinit var frameStatus: TextView
    private lateinit var preview: ImageView
    private lateinit var previousButton: Button
    private lateinit var nextButton: Button

    private var libraries: List<LibraryPair> = emptyList()
    private var selectedLibrary = -1
    private var selectedFrame = 0
    private var selectedFrameCount = 0
    private var displayedBitmap: Bitmap? = null
    private var loadSequence = 0
    private var suppressSelection = false
    private var permissionRequestLaunched = false

    private val dataDirectory: File get() = File("/storage/emulated/0/mir2/Data")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        if (hasRequiredStorageAccess()) {
            permissionRequestLaunched = false
            scanLibraries()
        } else if (!permissionRequestLaunched) {
            requestStorageAccess()
        } else {
            status.text = "存储访问未授权。请在系统设置中允许访问所有文件，然后返回此页面。"
        }
    }

    private fun hasRequiredStorageAccess(): Boolean = if (Build.VERSION.SDK_INT >= 30) {
        Environment.isExternalStorageManager()
    } else {
        checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestStorageAccess() {
        permissionRequestLaunched = true
        if (Build.VERSION.SDK_INT >= 30) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")
            )
            try {
                startActivity(intent)
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), 9001)
        }
    }

    private fun buildUi() {
        window.statusBarColor = 0xff171512.toInt()
        window.navigationBarColor = 0xff171512.toInt()
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
            setBackgroundColor(0xff171512.toInt())
        }
        val title = TextView(this).apply {
            text = "Mir2 十周年素材预览器"
            textSize = 21f
            setTextColor(0xffffdfaa.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        page.addView(title, LinearLayout.LayoutParams(-1, 48))

        status = TextView(this).apply {
            text = "正在检查 /storage/emulated/0/mir2/Data"
            textSize = 13f
            setTextColor(0xffd4d0c8.toInt())
            setPadding(0, 8, 0, 12)
        }
        page.addView(status, LinearLayout.LayoutParams(-1, -2))

        selector = Spinner(this).apply {
            backgroundTintList = android.content.res.ColorStateList.valueOf(0xffd8c49d.toInt())
        }
        page.addView(selector, LinearLayout.LayoutParams(-1, 48))

        frameStatus = TextView(this).apply {
            text = "帧：—"
            textSize = 14f
            setTextColor(0xffffffff.toInt())
            setPadding(0, 10, 0, 10)
        }
        page.addView(frameStatus, LinearLayout.LayoutParams(-1, -2))

        preview = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(0xff29251e.toInt())
            contentDescription = "WIL 解码帧预览"
        }
        val previewScroll = ScrollView(this).apply {
            isFillViewport = true
            addView(preview, android.widget.FrameLayout.LayoutParams(-1, -1))
        }
        page.addView(previewScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        previousButton = Button(this).apply {
            text = "上一帧"
            isEnabled = false
            setOnClickListener { showFrame(selectedFrame - 1) }
        }
        nextButton = Button(this).apply {
            text = "下一帧"
            isEnabled = false
            setOnClickListener { showFrame(selectedFrame + 1) }
        }
        controls.addView(previousButton, LinearLayout.LayoutParams(0, 52, 1f).apply { marginEnd = 8 })
        controls.addView(nextButton, LinearLayout.LayoutParams(0, 52, 1f).apply { marginStart = 8 })
        page.addView(controls, LinearLayout.LayoutParams(-1, 60))

        setContentView(page)
        selector.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!suppressSelection && position in libraries.indices) {
                    selectedLibrary = position
                    selectedFrame = 0
                    inspectSelectedLibrary()
                }
            }
        }
    }

    private fun scanLibraries() {
        val data = dataDirectory
        if (!data.isDirectory) {
            status.text = "未找到素材目录：${data.absolutePath}"
            libraries = emptyList()
            updateLibrarySelector()
            return
        }
        val files = data.listFiles()?.filter { it.isFile }.orEmpty()
        val wixByBase = files.filter { it.extension.equals("wix", true) }
            .associateBy { it.nameWithoutExtension.lowercase(Locale.ROOT) }
        libraries = files.asSequence()
            .filter { it.extension.equals("wil", true) }
            .mapNotNull { wil ->
                val wix = wixByBase[wil.nameWithoutExtension.lowercase(Locale.ROOT)] ?: return@mapNotNull null
                LibraryPair(wil.nameWithoutExtension, wil, wix)
            }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
            .toList()

        val optionalDb = listOf("Monster.DB", "Magic.DB")
            .filter { File(data, it).isFile }
        status.text = "Data 素材库配对：${libraries.size} 组    可选 DB：${if (optionalDb.isEmpty()) "未发现（正常跳过）" else optionalDb.joinToString()}"
        updateLibrarySelector()
    }

    private fun updateLibrarySelector() {
        val names = libraries.map { pair ->
            "${pair.name}   (${pair.wil.length() / 1024} KiB)"
        }
        val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, names) {
            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
                return (super.getView(position, convertView, parent) as TextView).apply {
                    setTextColor(0xffffffff.toInt())
                    textSize = 15f
                }
            }
            override fun getDropDownView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
                return (super.getDropDownView(position, convertView, parent) as TextView).apply {
                    setTextColor(0xffffffff.toInt())
                    setBackgroundColor(0xff29251e.toInt())
                    textSize = 15f
                    setPadding(18, 14, 18, 14)
                }
            }
        }
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        suppressSelection = true
        selector.adapter = adapter
        suppressSelection = false
        if (libraries.isNotEmpty()) {
            selectedLibrary = 0
            selector.setSelection(0)
            inspectSelectedLibrary()
        } else {
            selectedLibrary = -1
            selectedFrameCount = 0
            frameStatus.text = "没有找到成对的 .wil / .wix 文件"
            preview.setImageDrawable(null)
            previousButton.isEnabled = false
            nextButton.isEnabled = false
        }
    }

    private fun inspectSelectedLibrary() {
        val pair = libraries.getOrNull(selectedLibrary) ?: return
        val sequence = ++loadSequence
        status.text = "正在读取 ${pair.name} 的 WIX 索引…"
        Thread({
            try {
                WilLibrary(pair.wil, pair.wix).use { library ->
                    val count = library.indexEntryCount
                    runOnUiThread {
                        if (sequence != loadSequence) return@runOnUiThread
                        selectedFrameCount = count
                        status.text = "${pair.name}：索引项 ${count}，空槽位会跳过"
                        showFrame(0)
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    if (sequence != loadSequence) return@runOnUiThread
                    selectedFrameCount = 0
                    frameStatus.text = "索引读取失败：${error.message}"
                    status.text = "${pair.name} 无法读取；请确认是完整原版 WIL/WIX，不是 Git LFS 指针文件。"
                    previousButton.isEnabled = false
                    nextButton.isEnabled = false
                }
            }
        }, "wil-index-read").start()
    }

    private fun showFrame(requestedIndex: Int) {
        val pair = libraries.getOrNull(selectedLibrary) ?: return
        if (selectedFrameCount <= 0) return
        val target = requestedIndex.coerceIn(0, selectedFrameCount - 1)
        val sequence = ++loadSequence
        frameStatus.text = "正在解码帧 $target / ${selectedFrameCount - 1}…"
        previousButton.isEnabled = target > 0
        nextButton.isEnabled = target < selectedFrameCount - 1
        Thread({
            try {
                WilLibrary(pair.wil, pair.wix).use { library ->
                    if (!library.hasImage(target)) {
                        runOnUiThread {
                            if (sequence == loadSequence) {
                                selectedFrame = target
                                frameStatus.text = "帧 $target：WIX 空索引槽位"
                                preview.setImageDrawable(null)
                            }
                        }
                        return@Thread
                    }
                    val (bitmap, info) = library.decode(target)
                    runOnUiThread {
                        if (sequence != loadSequence) {
                            bitmap.recycle()
                            return@runOnUiThread
                        }
                        displayedBitmap?.takeIf { !it.isRecycled }?.recycle()
                        displayedBitmap = bitmap
                        preview.setImageBitmap(bitmap)
                        selectedFrame = target
                        frameStatus.text = "帧 $target / ${selectedFrameCount - 1}    ${info.width}×${info.height}    偏移 ${info.drawX},${info.drawY}"
                        previousButton.isEnabled = target > 0
                        nextButton.isEnabled = target < selectedFrameCount - 1
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    if (sequence == loadSequence) {
                        frameStatus.text = "帧 $target 解码失败：${error.message}"
                        previousButton.isEnabled = target > 0
                        nextButton.isEnabled = target < selectedFrameCount - 1
                    }
                }
            }
        }, "wil-frame-decode").start()
    }

    override fun onDestroy() {
        loadSequence++
        displayedBitmap?.takeIf { !it.isRecycled }?.recycle()
        displayedBitmap = null
        super.onDestroy()
    }

    @Deprecated("Deprecated in Android API")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 9001 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            scanLibraries()
        } else if (requestCode == 9001) {
            Toast.makeText(this, "需要读取 /storage/emulated/0/mir2/Data 才能预览素材", Toast.LENGTH_LONG).show()
        }
    }
}
