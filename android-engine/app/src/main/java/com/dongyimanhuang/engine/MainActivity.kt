package com.dongyimanhuang.engine

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.net.Uri
import android.view.Choreographer
import android.view.View
import android.widget.GridLayout
import android.widget.TextView
import android.widget.Toast
import com.dongyimanhuang.engine.anim.AnimBatchManager
import com.dongyimanhuang.engine.anim.OriginalAnimConfig
import com.dongyimanhuang.engine.ui.AnimControlPanel
import com.dongyimanhuang.engine.ui.AnimGridAdapter

class MainActivity : Activity(), Choreographer.FrameCallback {
    private var lastFrameNanos = 0L
    private var frameLoopActive = false
    private var initialized = false
    private var permissionWarningShown = false
    private lateinit var batches: AnimBatchManager
    private lateinit var grid: AnimGridAdapter
    private lateinit var controls: AnimControlPanel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        setContentView(R.layout.activity_main)
        ensureStorageAccess()
    }

    private fun ensureStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R &&
            checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), 41)
            return
        }
        initializePreview()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) {
            if (grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) initializePreview()
            else Toast.makeText(this, "需要存储读取权限才能扫描 mir2/Data 素材", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager() && !initialized) {
                initializePreview()
            } else if (!Environment.isExternalStorageManager() && !initialized && !permissionWarningShown) {
                permissionWarningShown = true
                Toast.makeText(this, "请在系统设置中允许本应用访问所有文件后返回", Toast.LENGTH_LONG).show()
            }
        }
        if (initialized) startFrameLoop()
    }

    override fun onPause() {
        stopFrameLoop()
        super.onPause()
    }

    override fun onDestroy() {
        stopFrameLoop()
        if (::grid.isInitialized) grid.clear()
        super.onDestroy()
    }

    private fun initializePreview() {
        if (initialized) return
        initialized = true
        val groups = OriginalAnimConfig.buildAllAnimGroups()
        batches = AnimBatchManager(groups)
        val gridView = findViewById<GridLayout>(R.id.grid_anim_container)
        grid = AnimGridAdapter(this, gridView)
        controls = AnimControlPanel(findViewById(R.id.control_panel_root), batches, grid, ::refreshBatch)
        refreshBatch()
        startFrameLoop()
    }

    private fun refreshBatch() {
        grid.bindBatch(batches.getCurrentBatch(), controls.currentSpeed)
        findViewById<TextView>(R.id.tv_page_status).text =
            "第 ${batches.currentPageIndex + 1} / ${batches.getTotalPageCount()} 组"
    }

    private fun startFrameLoop() {
        if (!initialized || frameLoopActive) return
        frameLoopActive = true
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun stopFrameLoop() {
        if (!frameLoopActive) return
        frameLoopActive = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!frameLoopActive || !initialized) return
        val deltaMs = if (lastFrameNanos == 0L) 16L else ((frameTimeNanos - lastFrameNanos) / 1_000_000L).coerceIn(0L, 100L)
        lastFrameNanos = frameTimeNanos
        grid.tickAll(deltaMs)
        controls.tickAutoSwitch(deltaMs)
        Choreographer.getInstance().postFrameCallback(this)
    }

    companion object {
        init { System.loadLibrary("mir2engine") }
        @JvmStatic private external fun nativeDecodeWilImage(root: String, library: String, index: Int): IntArray?
        fun decodeWilImageNative(root: String, library: String, index: Int): IntArray? =
            nativeDecodeWilImage(root, library, index)
    }
}
