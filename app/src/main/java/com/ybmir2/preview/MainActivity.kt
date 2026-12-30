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
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.Spinner
import android.widget.LinearLayout
import android.widget.TextView
import com.ybmir2.preview.index.AnimGroup
import com.ybmir2.preview.index.AnimIndexLoader
import com.ybmir2.preview.index.CatalogItem
import com.ybmir2.preview.index.MdbCatalogReader
import com.ybmir2.preview.index.ProtoAnimResult
import com.ybmir2.preview.index.MagicItem
import com.ybmir2.preview.index.MonsterItem
import com.ybmir2.preview.version.VersionManager
import com.ybmir2.preview.mapping.AppearanceMapping
import java.io.File

class MainActivity : Activity() {
    private val defaultDataRoot = File("/storage/emulated/0/mir2/Data")
    private var activeDataRoot = defaultDataRoot
    private val versionManager = VersionManager()
    private lateinit var appearanceMapping: AppearanceMapping
    private var versions = emptyList<VersionManager.VersionInfo>()
    private var versionPickerInitialized = false
    private var ignoreInitialVersionSelection = true
    private lateinit var versionPicker: Spinner
    private val groups = mutableListOf<AnimGroup>()
    private val catalogItems = mutableListOf<CatalogItem>()
    private val indexLoader = AnimIndexLoader()
    private lateinit var preview: PreviewView
    private lateinit var status: TextView
    private lateinit var listPanel: LinearLayout
    private var selected = -1
    private var speed = 1f
    private var loop = true
    private var mappingLoaded = false
    private var resolved: ProtoAnimResult? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        appearanceMapping = AppearanceMapping(this, versionManager)
        checkPermissionAndLoad()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && hasStorageAccess() && !mappingLoaded) loadIndex()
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
            setTextColor(Color.WHITE)
            textSize = 13f
            text = "正在初始化"
            setPadding(4, 8, 4, 8)
        }
        root.addView(status)
        versionPicker = Spinner(this)
        root.addView(versionPicker, LinearLayout.LayoutParams(-1, -2))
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
        loadVersionOptions()
        if (!activeDataRoot.isDirectory) {
            status.text = "未找到素材目录：${activeDataRoot.path}"
            return
        }
        val scanned = activeDataRoot.listFiles()?.filter {
            it.isFile && it.extension.equals("wil", true)
        }.orEmpty()
        val paired = scanned.count {
            File(it.parentFile, it.nameWithoutExtension + ".wix").isFile ||
                File(it.parentFile, it.nameWithoutExtension + ".WIX").isFile
        }

        mappingLoaded = indexLoader.loadMapping(activeDataRoot.path)
        groups.clear()
        groups += indexLoader.loadAllGroups(activeDataRoot)
        catalogItems.clear()
        try {
            val database = MdbCatalogReader().load(activeDataRoot)
            catalogItems += database.magic.map { CatalogItem.Magic(it) }
            catalogItems += database.monsters.map { CatalogItem.Monster(it) }
        } catch (error: Exception) {
            status.text = "MDB读取失败：${error.message ?: error.javaClass.simpleName}；仅显示本地帧组配置。"
        }

        listPanel.removeAllViews()
        if (catalogItems.isNotEmpty()) {
            catalogItems.forEachIndexed { index, item ->
                val detail = when (item) {
                    is CatalogItem.Magic -> "技能 · MagID=${item.item.magId} · Effect=${item.item.effect}"
                    is CatalogItem.Monster -> "怪物 · Appr=${item.item.appr}"
                }
                addListRow("${item.displayName}  [$detail]") { select(index) }
            }
        } else {
            groups.forEachIndexed { index, group ->
                addListRow("${group.name}  [${group.type}]  ${group.comment}") { select(index) }
            }
        }

        val source = if (catalogItems.isNotEmpty()) "Database.mdb：技能 ${catalogItems.count { it is CatalogItem.Magic }} 条，怪物 ${catalogItems.count { it is CatalogItem.Monster }} 条"
            else "数据库不可用，帧组配置 ${groups.size} 组"
        status.text = "$source；扫描到 ${scanned.size} 个 WIL（配对 WIX：${paired}）；映射表：${if (mappingLoaded) "已加载" else "缺失/未加载"}。真实 WIL/WIX 帧解码尚未接入。"
        if (catalogItems.isNotEmpty() || groups.isNotEmpty()) select(0)
    }


    private fun loadVersionOptions() {
        if (versionPickerInitialized) return
        versions = versionManager.scanVersionList()
        val labels = listOf("公共素材 / 默认版本") + versions.map { it.name }
        versionPicker.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        versionPicker.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (ignoreInitialVersionSelection) {
                    ignoreInitialVersionSelection = false
                    return
                }
                if (position == 0) {
                    val hadVersion = versionManager.selectedVersion != null
                    versionManager.clearSelection()
                    activeDataRoot = defaultDataRoot
                    if (hadVersion) loadIndex()
                } else {
                    loadVersion(versions[position - 1])
                }
            }
        }
        versionPickerInitialized = true
    }

    private fun loadVersion(info: VersionManager.VersionInfo) {
        status.text = "正在只读加载版本 ${info.name} 的 Monster.DB / Magic.DB…"
        Thread {
            val result = runCatching { versionManager.loadVersion(info) }
            runOnUiThread {
                result.onFailure { error ->
                    status.text = "版本 ${info.name} 加载失败：${error.message ?: error.javaClass.simpleName}"
                }.onSuccess { loaded ->
                    val versionData = File(loaded.clientRoot, "Data")
                    activeDataRoot = when {
                        versionData.isDirectory -> versionData
                        loaded.clientRoot.isDirectory -> loaded.clientRoot
                        else -> defaultDataRoot
                    }
                    mappingLoaded = indexLoader.loadMapping(activeDataRoot.path)
                    groups.clear()
                    groups += indexLoader.loadAllGroups(activeDataRoot)
                    catalogItems.clear()
                    catalogItems += loaded.magic.map { row ->
                        CatalogItem.Magic(
                            MagicItem(
                                magId = row.intField("MagID", "MagId") ?: row.id,
                                name = row.name,
                                effectType = row.intField("EffectType") ?: 0,
                                effect = row.id
                            )
                        )
                    }
                    catalogItems += loaded.monsters.map { row ->
                        CatalogItem.Monster(MonsterItem(row.name, row.id))
                    }
                    listPanel.removeAllViews()
                    catalogItems.forEachIndexed { index, item ->
                        val detail = when (item) {
                            is CatalogItem.Magic -> "技能 · MagID=${item.item.magId} · Effect=${item.item.effect}"
                            is CatalogItem.Monster -> "怪物 · Appr=${item.item.appr}"
                        }
                        addListRow("${item.displayName}  [$detail]") { select(index) }
                    }
                    val warning = loaded.warnings.joinToString("；").let {
                        if (it.isBlank()) "" else "；$it"
                    }
                    status.text = "版本 ${info.name}：只读怪物 ${loaded.monsters.size} 条、技能 ${loaded.magic.size} 条；素材目录 ${activeDataRoot.path}$warning"
                    if (catalogItems.isNotEmpty()) select(0)
                }
            }
        }.start()
    }

    private fun addListRow(label: String, action: () -> Unit) {
        listPanel.addView(TextView(this).apply {
            text = label
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(12, 12, 12, 12)
            setOnClickListener { action() }
        })
    }

    private fun select(index: Int) {
        if (catalogItems.isNotEmpty()) {
            if (index !in catalogItems.indices) return
            selected = index
            val item = catalogItems[index]
            resolved = if (versionManager.selectedVersion != null) {
                when (item) {
                    is CatalogItem.Magic -> appearanceMapping.lookupMagic(item.item.effect)?.toProtoResult()
                    is CatalogItem.Monster -> appearanceMapping.lookupMonster(item.item.appr)?.toProtoResult()
                }
            } else {
                when (item) {
                    is CatalogItem.Magic -> indexLoader.feedMagic(item.item.effect)
                    is CatalogItem.Monster -> indexLoader.feedMonster(item.item.appr)
                }
            }
            val detail = when (item) {
                is CatalogItem.Magic -> "Magic MagID=${item.item.magId}, EffectType=${item.item.effectType}, Effect=${item.item.effect}"
                is CatalogItem.Monster -> "Monster Appr=${item.item.appr}"
            }
            val result = resolved
            status.text = if (result == null) {
                "${item.displayName}（$detail）：${if (versionManager.selectedVersion != null) "缺少外观映射" else "模拟协议 Effect/Appr 映射未命中"}。"
            } else {
                "${item.displayName}（$detail）：协议解析与映射命中；WIL=${result.wilName}, raw=${result.startRawIdx}, frames=${result.frameCount}, blend=${result.blendMode}, delay=${result.frameDelayMs}ms。解码器尚未接通，暂不播放。"
            }
            preview.label = item.displayName
            preview.invalidate()
            return
        }
        if (index !in groups.indices) return
        selected = index
        val group = groups[index]
        resolved = null
        preview.label = group.comment.ifBlank { group.name }
        preview.invalidate()
        updateStatus()
    }

    private fun updateStatus() {
        val item = catalogItems.getOrNull(selected)
        if (item != null) {
            val result = resolved
            status.text = if (result == null) "${item.displayName} · ${if (versionManager.selectedVersion != null) "缺少外观映射" else "映射未命中"} · ${speed}x · ${if (loop) "循环" else "单次"}"
            else "${item.displayName} · ${result.frameCount} 帧 · ${speed}x · ${if (loop) "循环" else "单次"}；等待 WIL/WIX 解码"
            return
        }
        val group = groups.getOrNull(selected)
        status.text = if (group == null) "请将 Database.mdb 和映射 CSV 放入 Data 目录" else
            "${group.name} · ${group.frameCount} 帧配置 · ${speed}x · ${if (loop) "循环" else "单次"} · ${group.blendMode}；当前尚未解码真实帧"
    }

    private class PreviewView(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var label: String = "Mir2 素材帧组预览"
        var speed = 1f
        var loop = true
        private var playing = true

        fun togglePlayback() {
            playing = !playing
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(Color.rgb(34, 38, 46))
            val cell = 32f
            paint.color = Color.rgb(43, 48, 58)
            for (y in 0..(height / cell).toInt()) for (x in 0..(width / cell).toInt()) {
                if ((x + y) % 2 == 0) canvas.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, paint)
            }
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 18f
            canvas.drawText(label, width / 2f, height / 2f, paint)
            paint.textSize = 12f
            canvas.drawText("DB + 模拟协议链路已接入 · 等待真实 WIL/WIX 解码", width / 2f, height / 2f + 28f, paint)
        }
    }
}
