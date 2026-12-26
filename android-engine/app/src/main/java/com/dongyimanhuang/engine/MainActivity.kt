package com.dongyimanhuang.engine

import android.app.Activity
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.util.Log
import android.view.Choreographer
import android.widget.Toast
import android.widget.AdapterView
import android.widget.Button
import android.widget.GridLayout
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import com.dongyimanhuang.engine.anim.AnimGroup
import com.dongyimanhuang.engine.anim.ContiguousAnimGroupBuilder
import com.dongyimanhuang.engine.anim.HumAction
import com.dongyimanhuang.engine.anim.HumAddressing
import com.dongyimanhuang.engine.debug.DumpDiagnostics
import com.dongyimanhuang.engine.ui.EntityPreviewAdapter
import com.dongyimanhuang.engine.ui.EntityPreviewItemView
import com.dongyimanhuang.engine.wil.WilLibraryScanner
import com.dongyimanhuang.engine.wil.WilNativeHelper

class MainActivity : Activity(), Choreographer.FrameCallback {
    private lateinit var adapter: EntityPreviewAdapter
    private lateinit var humPreview: EntityPreviewItemView
    private lateinit var diagnostic: TextView
    private lateinit var pageLabel: TextView
    private lateinit var previousButton: Button
    private lateinit var nextButton: Button
    private lateinit var speedSpinner: Spinner
    private lateinit var autoplaySwitch: Switch
    private var lastFrameNanos = 0L
    private var frameLoop = false
    private var initialized = false
    private var initializing = false
    private var autoplay = true
    private val speeds = floatArrayOf(0.5f, 1f, 2f, 3f, 5f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = 5894 or 1024 or 512
        setContentView(R.layout.activity_main)
        diagnostic = findViewById(R.id.tv_diagnostic)
        diagnostic.isLongClickable = true
        diagnostic.setOnLongClickListener {
            val report = DumpDiagnostics.snapshot()
            if (report.isBlank()) {
                Toast.makeText(this, "诊断日志尚未生成", Toast.LENGTH_SHORT).show()
            } else {
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("MirDump", report))
                Toast.makeText(this, "MirDump 诊断日志已复制，可粘贴发送", Toast.LENGTH_LONG).show()
            }
            true
        }
        pageLabel = findViewById(R.id.tv_page)
        previousButton = findViewById(R.id.btn_previous)
        nextButton = findViewById(R.id.btn_next)
        speedSpinner = findViewById(R.id.spinner_speed)
        autoplaySwitch = findViewById(R.id.switch_autoplay)
        humPreview = findViewById(R.id.hum_preview)
        adapter = EntityPreviewAdapter(this, findViewById<GridLayout>(R.id.grid_container))

        previousButton.setOnClickListener { if (adapter.previousPage()) updatePageControls() }
        nextButton.setOnClickListener { if (adapter.nextPage()) updatePageControls() }
        speedSpinner.setSelection(1)
        speedSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                val value = speeds.getOrElse(position) { 1f }
                adapter.setSpeedAll(value)
                if (::humPreview.isInitialized) humPreview.setSpeed(value)
            }
        }
        autoplaySwitch.setOnCheckedChangeListener { _, checked ->
            autoplay = checked
            adapter.setPlayingAll(checked)
            if (::humPreview.isInitialized) humPreview.setPlaying(checked)
        }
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
            DumpDiagnostics.reset()
            val paired = WilLibraryScanner(WilNativeHelper.rootPath).scan()
            paired.forEach { Log.i(TAG, "paired library stem=" + it.stem + " wil=" + it.wilFile.absolutePath + " wix=" + it.wixFile.absolutePath) }
            val unique = paired.groupBy { it.stem.lowercase() }
            val countCache = HashMap<String, Int>()
            fun libraryCount(lib: String): Int = countCache.getOrPut(lib.lowercase()) {
                val matches = unique[lib.lowercase()].orEmpty()
                if (matches.size != 1) {
                    Log.w(TAG, "skip library=" + lib + ": expected one WIL/WIX pair, found " + matches.size)
                    0
                } else WilNativeHelper.count(lib).also { Log.i(TAG, "library frames=" + lib + " count=" + it) }
            }

            DumpDiagnostics.libraries(paired, ::libraryCount)
            if (libraryCount("Hum") > 0) DumpDiagnostics.frameSegments("Hum")
            else Log.w(TAG, "MirDump skip Hum segment scan: missing or ambiguous paired library")
            if (libraryCount("Prguse") > 0) {
                DumpDiagnostics.frameSegments("Prguse")
            } else {
                Log.w(TAG, "MirDump skip Prguse segment scan: missing or ambiguous paired library")
            }

            // Dump valid contiguous frame segments for every plausible monster/object
            // library found on the device. Do not assume a single fixed name such as "Mon".
            val monsterPrefixes = listOf("mon", "mob", "m0", "creature", "object")
            val monsterLibraries = paired
                .map { it.stem }
                .distinctBy { it.lowercase() }
                .filter { stem -> monsterPrefixes.any { stem.lowercase().startsWith(it) } }
            DumpDiagnostics.recordMonsterCandidates(monsterLibraries)
            monsterLibraries.forEach { lib ->
                if (libraryCount(lib) > 0) DumpDiagnostics.frameSegments(lib)
                else Log.w(TAG, "MirDump skip candidate segment scan: $lib missing or ambiguous")
            }

            // Skill/effect libraries are discovered from the actual paired WIL/WIX
            // filenames. Do not assume every installation uses only Prguse.wil.
            val skillPrefixes = listOf("prguse", "magic", "skills", "skill", "spell", "effect", "eff")
            val skillLibraries = paired
                .map { it.stem }
                .distinctBy { it.lowercase() }
                .filter { stem -> skillPrefixes.any { stem.lowercase().startsWith(it) } }
            DumpDiagnostics.recordSkillCandidates(skillLibraries)

            // Summarize raw index records for every discovered monster and skill
            // library. This bypasses strict render-layout validation so a rejected
            // renderer library still appears in the diagnostic report.
            val diagnosticLibraries = (monsterLibraries + skillLibraries)
                .distinctBy { it.lowercase() }
            diagnosticLibraries.forEach { lib ->
                val rawRows = WilNativeHelper.loadRawIndexInfo(lib)
                DumpDiagnostics.rawFrameSegments(lib, rawRows, rawRows.size)
            }

            // One preview cell represents one contiguous run of valid native WIL
            // records. Keep invalid rows in the input so they split adjacent runs.
            // These are scan-derived preview segments, not semantic attack/idle
            // definitions; loop/action meaning remains configuration data.
            val groups = mutableListOf<AnimGroup>()
            val rawPreviewPrefixes = listOf("mon", "mob", "m0", "creature", "object",
                "prguse", "magic", "skills", "skill", "spell", "effect", "eff")
            val rawPreviewLibraries = paired
                .map { it.stem }
                .distinctBy { it.lowercase() }
                .filter { stem -> rawPreviewPrefixes.any { stem.lowercase().startsWith(it) } }

            rawPreviewLibraries.forEach { lib ->
                if (libraryCount(lib) <= 0) return@forEach
                val rawRows = WilNativeHelper.loadRawIndexInfo(lib)
                val libraryGroups = ContiguousAnimGroupBuilder.build(lib, rawRows)
                Log.i(TAG, "segment preview library=$lib rawRows=${rawRows.size} groups=${libraryGroups.size}")
                libraryGroups.forEachIndexed { index, group ->
                    Log.i(TAG, "AnimBuild[$index] ${group.groupTitle} start=${group.startFrameIndex} count=${group.frameCount} loop=${group.isLoop}")
                }
                groups += libraryGroups
            }
            Log.i(TAG, "===== AnimBuild total groups=${groups.size} =====")
            groups.forEachIndexed { index, group ->
                Log.i(TAG, "AnimBuild[$index] lib=${group.libFileName} title=${group.groupTitle} start=${group.startFrameIndex} count=${group.frameCount} loop=${group.isLoop}")
            }

            val humCount = libraryCount("Hum")
            val humSegment = HumAddressing.segment(HumAction.Stand, 0)
            val humGroup = AnimGroup("Hum", "人物 dir0 待机", humSegment.start, humSegment.count, humSegment.loop)
            val humEnd = humGroup.startFrameIndex.toLong() + humGroup.frameCount
            val hasHum = humCount > 0 && humGroup.startFrameIndex >= 0 && humGroup.frameCount > 0 && humEnd <= humCount

            // Native-only index diagnostic: include every index row, including invalid dimensions.
            val monsterDiagnosticLibrary = monsterLibraries.firstOrNull { it.equals("Mon1", true) }
                ?: monsterLibraries.firstOrNull()
            if (monsterDiagnosticLibrary != null) {
                val rawRows = WilNativeHelper.loadRawIndexInfo(monsterDiagnosticLibrary)
                DumpDiagnostics.rawFrameDimensions(monsterDiagnosticLibrary, rawRows, rawRows.size)
            } else {
                DumpDiagnostics.rawFrameDimensions("NONE", emptyList(), 0)
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                initializing = false
                if (hasHum) {
                    humPreview.bind(humGroup, speeds[speedSpinner.selectedItemPosition.coerceIn(0, speeds.lastIndex)])
                    humPreview.setPlaying(autoplay)
                } else Log.w(TAG, "Hum dir0 Stand unavailable: count=" + humCount)
                diagnostic.text = "配对库 " + paired.size + " · Hum=" + humCount + " 帧 · 怪物/技能候选组 " + groups.size + " · 长按复制 MirDump"
                adapter.bindData(groups, speeds[speedSpinner.selectedItemPosition.coerceIn(0, speeds.lastIndex)])
                adapter.setPlayingAll(autoplay)
                initialized = true
                updatePageControls()
                startLoop()
            }
        }, "EntityBootstrap").start()
    }

    private fun updatePageControls() {
        pageLabel.text = "第 " + (adapter.currentPage + 1) + " / " + adapter.pageCount + " 页 · " + adapter.itemCount + " 组"
        previousButton.isEnabled = adapter.currentPage > 0
        nextButton.isEnabled = adapter.currentPage + 1 < adapter.pageCount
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
        if (autoplay) {
            adapter.tickAll(delta)
            if (::humPreview.isInitialized) humPreview.tick(delta)
        }
        Choreographer.getInstance().postFrameCallback(this)
    }

    companion object {
        private const val TAG = "MirLoad"
        init { System.loadLibrary("mir2engine") }
        @JvmStatic private external fun nativeGetWilImageCount(root: String, library: String): Int
        @JvmStatic private external fun nativeGetWilIndexInfo(root: String, library: String): IntArray?
        @JvmStatic private external fun nativeGetWilRawIndexInfo(root: String, library: String): IntArray?
        @JvmStatic private external fun nativeDecodeWilImage(root: String, library: String, index: Int): IntArray?
        fun getWilImageCountNative(root: String, library: String) = nativeGetWilImageCount(root, library)
        fun getWilIndexInfoNative(root: String, library: String) = nativeGetWilIndexInfo(root, library)
        fun getWilRawIndexInfoNative(root: String, library: String) = nativeGetWilRawIndexInfo(root, library)
        fun decodeWilImageNative(root: String, library: String, index: Int) = nativeDecodeWilImage(root, library, index)
    }
}
