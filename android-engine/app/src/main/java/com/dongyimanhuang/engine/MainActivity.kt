package com.dongyimanhuang.engine

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.util.Log
import android.view.Choreographer
import android.widget.GridLayout
import android.widget.TextView
import com.dongyimanhuang.engine.anim.AnimGroup
import com.dongyimanhuang.engine.debug.DumpDiagnostics
import com.dongyimanhuang.engine.anim.HumAction
import com.dongyimanhuang.engine.anim.HumAddressing
import com.dongyimanhuang.engine.anim.MonsterConfig
import com.dongyimanhuang.engine.anim.SkillConfig
import com.dongyimanhuang.engine.ui.EntityPreviewAdapter
import com.dongyimanhuang.engine.wil.WilLibraryScanner
import com.dongyimanhuang.engine.wil.WilNativeHelper

class MainActivity : Activity(), Choreographer.FrameCallback {
    private lateinit var adapter: EntityPreviewAdapter
    private lateinit var diagnostic: TextView
    private var lastFrameNanos = 0L
    private var frameLoop = false
    private var initialized = false
    private var initializing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = 5894 or 1024 or 512
        setContentView(R.layout.activity_main)
        diagnostic = findViewById(R.id.tv_diagnostic)
        adapter = EntityPreviewAdapter(this, findViewById<GridLayout>(R.id.grid_container))
        ensureStorageAccess()
    }

    private fun ensureStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (Build.VERSION.SDK_INT < 30 &&
            checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), 41)
            return
        }
        initializeEntities()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) {
            if (grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) initializeEntities()
            else diagnostic.text = "未获得素材读取权限"
        }
    }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager() && !initialized) initializeEntities()
        if (initialized) startLoop()
    }

    override fun onPause() { stopLoop(); super.onPause() }

    private fun initializeEntities() {
        if (initialized || initializing) return
        initializing = true
        Thread({
            val scanner = WilLibraryScanner(WilNativeHelper.rootPath)
            val paired = scanner.scan()
            paired.forEach {
                Log.i(TAG, "paired library stem=${it.stem} wil=${it.wilFile.absolutePath} wix=${it.wixFile.absolutePath}")
            }
            Log.i(TAG, "paired libs=${paired.joinToString { it.stem }}")

            val unique = paired.groupBy { it.stem.lowercase() }
            val countCache = HashMap<String, Int>()
            fun libraryCount(lib: String): Int {
                val key = lib.lowercase()
                return countCache.getOrPut(key) {
                    val matches = unique[key].orEmpty()
                    if (matches.size != 1) {
                        Log.w(TAG, "skip library=$lib: expected one WIL/WIX pair, found ${matches.size}")
                        0
                    } else WilNativeHelper.count(lib).also { count ->
                        Log.i(TAG, "library frames=$lib count=$count")
                    }
                }
            }

            DumpDiagnostics.libraries(paired, ::libraryCount)
            DumpDiagnostics.humSegments("Hum")

            val groups = mutableListOf<AnimGroup>()
            fun appendIfValid(group: AnimGroup, category: String) {
                val total = libraryCount(group.libFileName)
                val endExclusive = group.startFrameIndex.toLong() + group.frameCount.toLong()
                if (total <= 0) {
                    Log.w(TAG, "skip $category ${group.groupTitle}: library ${group.libFileName} missing/unreadable")
                } else if (group.startFrameIndex < 0 || group.frameCount <= 0 || endExclusive > total) {
                    Log.w(TAG, "skip $category ${group.groupTitle}: range=${group.startFrameIndex}..${endExclusive - 1}, frames=$total")
                } else {
                    val metadata = WilNativeHelper.loadIndexInfo(group.libFileName)
                    val missingIndex = (group.startFrameIndex until endExclusive.toInt()).firstOrNull { it !in metadata }
                    if (missingIndex != null) {
                        Log.w(TAG, "skip $category ${group.groupTitle}: frame metadata unavailable at index=$missingIndex (library preview metadata rows=${metadata.size})")
                    } else {
                        groups += group
                        Log.i(TAG, "group accepted category=$category title=${group.groupTitle} lib=${group.libFileName} start=${group.startFrameIndex} count=${group.frameCount} loop=${group.isLoop}")
                    }
                }
            }

            val humCount = libraryCount("Hum")
            if (humCount > 0) {
                for (direction in 0..7) {
                    for (action in HumAction.values()) {
                        val segment = HumAddressing.segment(action, direction)
                        appendIfValid(AnimGroup("Hum", "人物 dir$direction ${action.label}", segment.start, segment.count, segment.loop), "Hum")
                    }
                }
            }

            // Monster and skill offsets/library names are unverified for this asset set.
            // Do not create empty preview groups until the diagnostic dump identifies real blocks.
            MonsterConfig.list.forEach { define ->
                Log.w(TAG, "skip Monster:${'$'}{define.name}: awaiting verified library name and frame block")
            }
            SkillConfig.list.forEach { group ->
                Log.w(TAG, "skip Skill:${'$'}{group.groupTitle}: awaiting verified library name and frame block")
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                initializing = false
                val humFrames = countCache["hum"] ?: 0
                Log.i(TAG, "Hum frames=$humFrames")
                diagnostic.text = "配对库 ${paired.size} · Hum=$humFrames 帧 · 已载入动画组 ${groups.size}"
                adapter.bindData(groups, 1f)
                initialized = true
                startLoop()
            }
        }, "EntityBootstrap").start()
    }

    private fun startLoop() {
        if (frameLoop || !initialized) return
        frameLoop = true
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun stopLoop() {
        if (!frameLoop) return
        frameLoop = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!frameLoop) return
        val delta = if (lastFrameNanos == 0L) 16L else ((frameTimeNanos - lastFrameNanos) / 1_000_000L).coerceIn(0L, 100L)
        lastFrameNanos = frameTimeNanos
        adapter.tickAll(delta)
        Choreographer.getInstance().postFrameCallback(this)
    }

    companion object {
        private const val TAG = "MirLoad"
        init { System.loadLibrary("mir2engine") }
        @JvmStatic private external fun nativeGetWilImageCount(root: String, library: String): Int
        @JvmStatic private external fun nativeGetWilIndexInfo(root: String, library: String): IntArray?
        @JvmStatic private external fun nativeDecodeWilImage(root: String, library: String, index: Int): IntArray?
        fun getWilImageCountNative(root: String, library: String) = nativeGetWilImageCount(root, library)
        fun getWilIndexInfoNative(root: String, library: String) = nativeGetWilIndexInfo(root, library)
        fun decodeWilImageNative(root: String, library: String, index: Int) = nativeDecodeWilImage(root, library, index)
    }
}
