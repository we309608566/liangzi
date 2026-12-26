package com.ybmir2.preview

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import com.ybmir2.preview.jni.NativeSpriteBridge
import com.ybmir2.preview.logic.AssetFileManager
import com.ybmir2.preview.logic.WilLibrary
import java.util.concurrent.Executors
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var glView: GLSurfaceView
    private lateinit var librarySpinner: Spinner
    private lateinit var frameBar: SeekBar
    private lateinit var status: TextView
    private var libraries: List<WilLibrary> = emptyList()
    @Volatile private var frameCount = 0
    @Volatile private var selectedFrame = 0
    @Volatile private var surfaceWidth = 1
    @Volatile private var surfaceHeight = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = 5894 or 1024 or 512
        buildUi()
        ensureStorageAccess()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(24, 24, 24))
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 6, 12, 6)
        }
        librarySpinner = Spinner(this)
        controls.addView(librarySpinner, LinearLayout.LayoutParams(0, 48, 2f))
        frameBar = SeekBar(this).apply { max = 0; isEnabled = false }
        controls.addView(frameBar, LinearLayout.LayoutParams(0, 48, 3f))
        status = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 12f; text = "等待扫描 /storage/emulated/0/mir2"
        }
        controls.addView(status, LinearLayout.LayoutParams(0, 48, 2f))
        root.addView(controls, LinearLayout.LayoutParams(-1, 56))
        glView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(object : GLSurfaceView.Renderer {
                override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                    NativeSpriteBridge.nativeSurfaceCreated()
                }
                override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                    surfaceWidth = width.coerceAtLeast(1); surfaceHeight = height.coerceAtLeast(1)
                    NativeSpriteBridge.nativeSurfaceChanged(surfaceWidth, surfaceHeight)
                }
                override fun onDrawFrame(gl: GL10?) {
                    if (frameCount > 0) NativeSpriteBridge.nativeDecodeAndRender(
                        selectedFrame, surfaceWidth / 2f, surfaceHeight / 2f
                    ) else NativeSpriteBridge.nativeClear()
                }
            })
            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
        root.addView(glView, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        librarySpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (position in libraries.indices) openLibrary(libraries[position])
            }
        }
        frameBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                selectedFrame = progress
                status.text = "索引帧 ${selectedFrame} / ${frameCount.coerceAtLeast(1)}"
                glView.requestRender()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
    }

    private fun ensureStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = android.net.Uri.parse("package:$packageName")
                })
            } else scanLibraries()
        } else if (checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), 41)
        } else scanLibraries()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) {
            if (grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) scanLibraries()
            else status.text = "没有读取存储权限，无法扫描 mir2 素材目录"
        }
    }

    override fun onResume() {
        super.onResume()
        if (::glView.isInitialized) glView.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager() && libraries.isEmpty()) scanLibraries()
    }

    override fun onPause() {
        if (::glView.isInitialized) glView.onPause()
        super.onPause()
    }

    private fun scanLibraries() {
        status.text = "正在扫描 WIL/WIX 配对…"
        worker.execute {
            val found = AssetFileManager().scanLibraries()
            runOnUiThread {
                libraries = found
                librarySpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
                    found.map { "${it.name}  (${it.wil.parentFile?.name ?: ""})" })
                if (found.isEmpty()) status.text = "未找到配对的 WIL/WIX；检查 mir2 目录及授权"
            }
        }
    }

    private fun openLibrary(library: WilLibrary) {
        status.text = "正在验证 ${library.name}…"
        worker.execute {
            val ok = NativeSpriteBridge.nativeOpen(library.wil.absolutePath, library.wix.absolutePath)
            val count = if (ok) NativeSpriteBridge.nativeImageCount() else 0
            val error = if (ok) "" else NativeSpriteBridge.nativeLastError()
            runOnUiThread {
                frameCount = count
                selectedFrame = 0
                frameBar.max = (count - 1).coerceAtLeast(0)
                frameBar.isEnabled = count > 0
                frameBar.progress = 0
                status.text = if (ok) "${library.name}: $count 帧（索引调试视图）" else "加载失败：$error"
                glView.queueEvent { NativeSpriteBridge.nativeResetTextures() }
                glView.requestRender()
                if (!ok) Toast.makeText(this, error, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}
