package com.ybmir2.preview

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import com.ybmir2.preview.jni.NativeSpriteBridge
import com.ybmir2.preview.logic.AnimGroupDef
import com.ybmir2.preview.logic.AnimPlayer
import com.ybmir2.preview.logic.ActionGroupSelection
import com.ybmir2.preview.logic.AssetFileManager
import com.ybmir2.preview.logic.GroupWindowCache
import com.ybmir2.preview.logic.HumanActionTable
import com.ybmir2.preview.logic.HumActorSceneBuilder
import com.ybmir2.preview.logic.HumActorSceneRenderer
import com.ybmir2.preview.logic.HumWingPreviewRuntime
import com.ybmir2.preview.logic.HumWingSceneBuilder
import com.ybmir2.preview.logic.HumActorEffectRuntime
import com.ybmir2.preview.logic.HumActorEffectSceneBuilder
import com.ybmir2.preview.logic.HumBubbleShieldRuntime
import com.ybmir2.preview.logic.HumBubbleShieldSceneBuilder
import com.ybmir2.preview.logic.HumSpellEffectResolver
import com.ybmir2.preview.logic.HumSpellCastRuntime
import com.ybmir2.preview.logic.HumSpellEffectSceneBuilder
import com.ybmir2.preview.logic.HumLibraryRegistry
import com.ybmir2.preview.logic.HumResourceLookup
import com.ybmir2.preview.logic.MagicEntityManager
import com.ybmir2.preview.logic.DelphiFireGunTrailManager
import com.ybmir2.preview.logic.MagicResourceLookup
import com.ybmir2.preview.logic.ParadoxMagicDbReader
import com.ybmir2.preview.logic.OriginalAnimConfig
import com.ybmir2.preview.logic.WilLibrary
import java.util.concurrent.Executors
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class MainActivity : Activity(), Choreographer.FrameCallback {
    private val worker = Executors.newSingleThreadExecutor()
    private val player = AnimPlayer { advanceGroup() }
    private val humEffectRuntime = HumActorEffectRuntime()
    private val humBubbleShieldRuntime = HumBubbleShieldRuntime()
    private val humWingRuntime = HumWingPreviewRuntime()
    private val humSpellCastRuntime = HumSpellCastRuntime()
    private lateinit var glView: GLSurfaceView
    private lateinit var librarySpinner: Spinner
    private lateinit var groupSpinner: Spinner
    private lateinit var directionSpinner: Spinner
    private lateinit var speedSpinner: Spinner
    private lateinit var frameBar: SeekBar
    private lateinit var status: TextView
    private lateinit var playButton: Button
    private lateinit var loopCheck: CheckBox
    private lateinit var autoNextCheck: CheckBox
    private lateinit var actorRow: LinearLayout
    private lateinit var effectRow: LinearLayout
    private lateinit var wingRow: LinearLayout
    private lateinit var wingFeatureSpinner: Spinner
    private lateinit var wingMainSelfCheck: CheckBox
    private lateinit var wingBlendCheck: CheckBox
    private lateinit var wingBoFlagCheck: CheckBox
    private lateinit var wingTargetCheck: CheckBox
    private lateinit var bubbleShieldCheck: CheckBox
    private lateinit var bubbleShieldRow: LinearLayout
    private lateinit var spellEffectRow: LinearLayout
    private lateinit var spellEffectToggle: Button
    private lateinit var spellEffectSpinner: Spinner
    private lateinit var spellEffectFrameBar: SeekBar
    private lateinit var spellEffectInfo: TextView
    private lateinit var spellEventRow: LinearLayout
    private lateinit var magicPreviewRow: LinearLayout
    private lateinit var magicDefSpinner: Spinner
    private lateinit var magicLoadButton: Button
    private lateinit var magicPlayButton: Button
    private lateinit var fireGunPreviewButton: Button
    private lateinit var magicAutoCheck: CheckBox
    private lateinit var magicIniStatus: TextView
    private var importedServerMagicRecords = emptyList<com.ybmir2.preview.logic.ServerMagicRecord>()
    private var magicDbImportStatus: String? = null
    private var lastMagicRenderWarningShown: String? = null
    private val requestMagicDbFile = 7401
    private lateinit var spellAdvanceButton: Button
    private lateinit var spellServerResultButton: Button
    private lateinit var hitEffectButton: Button
    private lateinit var weaponBreakButton: Button
    private lateinit var actorSexSpinner: Spinner
    private lateinit var actorDressSpinner: Spinner
    private lateinit var actorWeaponSpinner: Spinner
    private lateinit var actorHairSpinner: Spinner
    @Volatile private var actorSex = 0
    @Volatile private var actorDress = 0
    @Volatile private var actorWeapon = 0
    @Volatile private var actorHairFeature = 0
    @Volatile private var actorDirection = 0
    @Volatile private var wingEffectFeature = 0
    @Volatile private var wingIsMainSelf = false
    @Volatile private var wingHasFocusOrMagicTarget = false
    @Volatile private var wingBlend = false
    @Volatile private var wingBoFlag = true
    @Volatile private var spellEffectActive = false
    @Volatile private var spellEffectNumber = 1
    @Volatile private var spellEffectFrame = 0
    @Volatile private var magicAutoSequence = false
    private var magicAutoNextIndex = 0
    private var actorDressValues = listOf(0)
    private var actorWeaponValues = listOf(0)
    private var actorHairValues = listOf(0)
    private var isUpdatingActorSpinners = false
    @Volatile private var humBodyImageCount = 0
    @Volatile private var humWeaponImageCount = 0
    private var libraries: List<WilLibrary> = emptyList()
    private var groupDefs: List<AnimGroupDef> = emptyList()
    private var activeGroup: AnimGroupDef? = null
    @Volatile private var groupCache: GroupWindowCache? = null
    @Volatile private var frameCount = 0
    @Volatile private var selectedFrame = 0
    @Volatile private var humActorLibraryReady = false
    @Volatile private var humActorLibraryIds: Map<String, Int> = emptyMap()
    @Volatile private var humHairImageCount = 0
    @Volatile private var humBodyLibraryPath: String? = null
    @Volatile private var renderHumActor = false
    @Volatile private var surfaceWidth = 1
    @Volatile private var surfaceHeight = 1
    private var frameLoopActive = false
    private var pendingRestore: Bundle? = null
    private var selectedGroupIndex = -1
    private var actionNames: List<String> = emptyList()
    private var hasDirectionalGroups = false
    private var isUpdatingGroupSpinners = false
    @Volatile private var isScanningLibraries = false
    private var isUpdatingLibrarySpinner = false

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersiveMode()
        pendingRestore = savedInstanceState
        buildUi()
        ensureStorageAccess()
    }

    private fun applyImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { controller ->
                controller.hide(android.view.WindowInsets.Type.systemBars())
                controller.systemBarsBehavior =
                    android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                (android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                    or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        activeGroup?.let { outState.putInt("restore_group", groupDefs.indexOf(it)) }
        libraries.getOrNull(librarySpinner.selectedItemPosition)?.let {
            outState.putString("restore_library", it.wil.absolutePath)
        }
        outState.putInt("restore_frame", player.framePosition)
        outState.putInt("restore_speed", speedSpinner.selectedItemPosition)
        outState.putBoolean("restore_loop", player.loop)
        outState.putBoolean("restore_auto", player.autoNext)
        outState.putBoolean("restore_playing", player.isPlaying)
        outState.putInt("restore_actor_sex", actorSex)
        outState.putInt("restore_actor_dress", actorDress)
        outState.putInt("restore_actor_weapon", actorWeapon)
        outState.putInt("restore_actor_hair", actorHairFeature)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(24, 24, 24))
        }
        val portrait = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
        val rowOne = LinearLayout(this).apply {
            orientation = if (portrait) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        librarySpinner = Spinner(this)
        status = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 12f; text = "等待扫描 /storage/emulated/0/mir2/Data"
            maxLines = 1
        }
        if (portrait) {
            rowOne.addView(librarySpinner, LinearLayout.LayoutParams(-1, dp(42)))
            rowOne.addView(status, LinearLayout.LayoutParams(-1, dp(32)))
            root.addView(rowOne, LinearLayout.LayoutParams(-1, dp(82)))
        } else {
            rowOne.addView(librarySpinner, LinearLayout.LayoutParams(0, dp(48), 2f))
            rowOne.addView(status, LinearLayout.LayoutParams(0, dp(48), 3f))
            root.addView(rowOne, LinearLayout.LayoutParams(-1, dp(58)))
        }

        groupSpinner = Spinner(this)
        directionSpinner = Spinner(this)
        speedSpinner = Spinner(this)
        speedSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("0.25x", "0.5x", "1x", "2x", "4x"))
        speedSpinner.setSelection(2)
        loopCheck = CheckBox(this).apply {
            text = "循环"; setTextColor(Color.WHITE); isChecked = false
        }
        autoNextCheck = CheckBox(this).apply {
            text = if (portrait) "自动" else "自动下一组"
            setTextColor(Color.WHITE); isChecked = false
        }
        val previous = Button(this).apply { text = if (portrait) "上一个组" else "◀组" }
        val next = Button(this).apply { text = if (portrait) "下一个组" else "组▶" }
        playButton = Button(this).apply { text = "暂停"; isEnabled = false }
        if (portrait) {
            val groupRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), 0, dp(10), 0)
                addView(groupSpinner, LinearLayout.LayoutParams(0, dp(44), 1f))
                addView(directionSpinner, LinearLayout.LayoutParams(dp(92), dp(44)))
            }
            root.addView(groupRow, LinearLayout.LayoutParams(-1, dp(46)))
            val optionRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), 0, dp(8), 0)
                addView(speedSpinner, LinearLayout.LayoutParams(0, dp(44), 1f))
                addView(loopCheck, LinearLayout.LayoutParams(0, dp(44), 1f))
                addView(autoNextCheck, LinearLayout.LayoutParams(0, dp(44), 1f))
            }
            root.addView(optionRow, LinearLayout.LayoutParams(-1, dp(46)))
            val transportRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(dp(8), 0, dp(8), 0)
                addView(previous, LinearLayout.LayoutParams(0, dp(44), 1f))
                addView(playButton, LinearLayout.LayoutParams(0, dp(44), 2f))
                addView(next, LinearLayout.LayoutParams(0, dp(44), 1f))
            }
            root.addView(transportRow, LinearLayout.LayoutParams(-1, dp(46)))
        } else {
            val rowTwo = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(2), dp(10), dp(2))
            }
            rowTwo.addView(groupSpinner, LinearLayout.LayoutParams(0, dp(46), 3f))
            rowTwo.addView(directionSpinner, LinearLayout.LayoutParams(dp(88), dp(46)))
            rowTwo.addView(speedSpinner, LinearLayout.LayoutParams(0, dp(46), 1f))
            rowTwo.addView(loopCheck, LinearLayout.LayoutParams(-2, dp(46)))
            rowTwo.addView(autoNextCheck, LinearLayout.LayoutParams(-2, dp(46)))
            rowTwo.addView(previous, LinearLayout.LayoutParams(dp(48), dp(46)))
            rowTwo.addView(playButton, LinearLayout.LayoutParams(-2, dp(46)))
            rowTwo.addView(next, LinearLayout.LayoutParams(dp(48), dp(46)))
            root.addView(rowTwo, LinearLayout.LayoutParams(-1, dp(50)))
        }

        actorSexSpinner = Spinner(this)
        actorDressSpinner = Spinner(this)
        actorWeaponSpinner = Spinner(this)
        actorHairSpinner = Spinner(this)
        actorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), 0, dp(6), 0)
            addView(actorSexSpinner, LinearLayout.LayoutParams(0, dp(40), 1f))
            addView(actorDressSpinner, LinearLayout.LayoutParams(0, dp(40), 1.4f))
            addView(actorWeaponSpinner, LinearLayout.LayoutParams(0, dp(40), 1.4f))
            addView(actorHairSpinner, LinearLayout.LayoutParams(0, dp(40), 1.2f))
            visibility = android.view.View.GONE
        }
        root.addView(actorRow, LinearLayout.LayoutParams(-1, dp(42)))
        hitEffectButton = Button(this).apply { text = "受击层测试" }
        weaponBreakButton = Button(this).apply { text = "武器破碎测试" }
        effectRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(hitEffectButton, LinearLayout.LayoutParams(0, dp(40), 1f))
            addView(weaponBreakButton, LinearLayout.LayoutParams(0, dp(40), 1f))
            visibility = android.view.View.GONE
        }
        root.addView(effectRow, LinearLayout.LayoutParams(-1, dp(42)))
        wingFeatureSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("无翼 0", "翼部 1", "翼部 2", "特殊翼 50"))
            isEnabled = false
        }
        wingMainSelfCheck = CheckBox(this).apply { text = "主角"; setTextColor(Color.WHITE) }
        wingBlendCheck = CheckBox(this).apply { text = "blend"; setTextColor(Color.WHITE) }
        wingBoFlagCheck = CheckBox(this).apply { text = "boFlag"; setTextColor(Color.WHITE); isChecked = true }
        wingTargetCheck = CheckBox(this).apply { text = "目标"; setTextColor(Color.WHITE) }
        wingRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(wingFeatureSpinner, LinearLayout.LayoutParams(0, dp(40), 1.25f))
            addView(wingMainSelfCheck, LinearLayout.LayoutParams(0, dp(40), 0.8f))
            addView(wingBlendCheck, LinearLayout.LayoutParams(0, dp(40), 0.8f))
            addView(wingBoFlagCheck, LinearLayout.LayoutParams(0, dp(40), 1f))
            addView(wingTargetCheck, LinearLayout.LayoutParams(0, dp(40), 0.8f))
            visibility = android.view.View.GONE
        }
        root.addView(wingRow, LinearLayout.LayoutParams(-1, dp(42)))
        bubbleShieldCheck = CheckBox(this).apply {
            text = "泡泡盾启用（诊断）"
            setTextColor(Color.WHITE)
            isChecked = false
        }
        bubbleShieldRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(8), 0)
            addView(bubbleShieldCheck, LinearLayout.LayoutParams(-1, dp(40)))
            visibility = android.view.View.GONE
        }
        root.addView(bubbleShieldRow, LinearLayout.LayoutParams(-1, dp(42)))
        spellEffectToggle = Button(this).apply { text = "施法附着层：关闭" }
        spellEffectSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                (1..90).map { "Effect $it" })
        }
        spellEffectInfo = TextView(this).apply {
            setTextColor(Color.LTGRAY)
            textSize = 11f
            text = "帧 0/10"
            gravity = Gravity.CENTER_VERTICAL
        }
        spellEffectRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(spellEffectToggle, LinearLayout.LayoutParams(0, dp(40), 1.1f))
            addView(spellEffectSpinner, LinearLayout.LayoutParams(0, dp(40), 1f))
            addView(spellEffectInfo, LinearLayout.LayoutParams(0, dp(40), 0.8f))
            visibility = android.view.View.GONE
        }
        root.addView(spellEffectRow, LinearLayout.LayoutParams(-1, dp(42)))
        spellEffectFrameBar = SeekBar(this).apply {
            max = HumSpellEffectResolver.spellFrameCount(spellEffectNumber) - 1
            progress = 0
        }
        root.addView(spellEffectFrameBar, LinearLayout.LayoutParams(-1, dp(30)))
        spellEffectFrameBar.visibility = android.view.View.GONE
        spellAdvanceButton = Button(this).apply { text = "原版时钟单步"; isEnabled = false }
        spellServerResultButton = Button(this).apply { text = "模拟服务端返回码 1"; isEnabled = false }
        spellEventRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(spellAdvanceButton, LinearLayout.LayoutParams(0, dp(40), 1f))
            addView(spellServerResultButton, LinearLayout.LayoutParams(0, dp(40), 1.3f))
            visibility = android.view.View.GONE
        }
        root.addView(spellEventRow, LinearLayout.LayoutParams(-1, dp(42)))

        magicDefSpinner = Spinner(this)
        magicLoadButton = Button(this).apply { text = "导入服务端 Magic.DB" }
        magicPlayButton = Button(this).apply { text = "播放技能"; isEnabled = false }
        magicAutoCheck = CheckBox(this).apply {
            text = "自动下一项"
            setTextColor(Color.WHITE)
        }
        magicPreviewRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(magicLoadButton, LinearLayout.LayoutParams(0, dp(42), 1.2f))
            addView(magicDefSpinner, LinearLayout.LayoutParams(0, dp(42), 1.7f))
            addView(magicPlayButton, LinearLayout.LayoutParams(0, dp(42), 1f))
            addView(magicAutoCheck, LinearLayout.LayoutParams(0, dp(42), 1f))
        }
        root.addView(magicPreviewRow, LinearLayout.LayoutParams(-1, dp(44)))
        fireGunPreviewButton = Button(this).apply { text = "FireGun 尾迹诊断预览" }
        root.addView(fireGunPreviewButton, LinearLayout.LayoutParams(-1, dp(42)))
        magicIniStatus = TextView(this).apply {
            text = "尚未导入服务端 Magic.DB；可从文件选择器载入实际数据库"
            setTextColor(Color.rgb(255, 196, 96)); textSize = 11f
            setPadding(dp(10), dp(2), dp(10), dp(2))
        }
        root.addView(magicIniStatus, LinearLayout.LayoutParams(-1, dp(28)))
        magicDefSpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, listOf("没有已加载的 Magic 定义")
        )
        magicLoadButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            startActivityForResult(intent, requestMagicDbFile)
        }
        magicPlayButton.setOnClickListener {
            val selected = MagicResourceLookup.listAll().getOrNull(magicDefSpinner.selectedItemPosition)
            if (selected == null) {
                Toast.makeText(this, "没有可播放的已验证 Magic 定义", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val assetStatus = HumLibraryRegistry.magicAssetStatus(selected.wilAssetKey)
            if (assetStatus != "可用") {
                val message = "无法播放 ${selected.name}：$assetStatus"
                status.text = message
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            MagicEntityManager.clear()
            DelphiFireGunTrailManager.clear()
            magicAutoNextIndex = magicDefSpinner.selectedItemPosition + 1
            magicAutoSequence = magicAutoCheck.isChecked
            MagicEntityManager.createMagic(selected.magicId, surfaceWidth / 2, surfaceHeight / 2)
            glView.requestRender()
            startAnimationLoop()
        }
        fireGunPreviewButton.setOnClickListener {
            val assetStatus = HumLibraryRegistry.magicAssetStatus("Magic")
            if (assetStatus != "可用") {
                val message = "FireGun 预览不可用：Magic.wil 图库未就绪（$assetStatus）"
                status.text = message
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            MagicEntityManager.clear()
            DelphiFireGunTrailManager.clear()
            val centerX = surfaceWidth / 2
            val centerY = surfaceHeight / 2
            val nowMs = System.nanoTime() / 1_000_000L
            // Diagnostic-only anchor: no actor/camera simulation is implied.
            DelphiFireGunTrailManager.create(
                createdAtMs = nowMs,
                currentRx = 0,
                currentRy = 0,
                casterRx = 0,
                casterRy = 0,
                flyX = centerX,
                flyY = centerY,
                assetKey = "Magic",
                effectBase = 930,
                layer = 3
            )
            status.text = "FireGun 原版尾迹诊断：Magic 930–935，固定画布中心锚点"
            glView.requestRender()
            startAnimationLoop()
        }
        magicAutoCheck.setOnCheckedChangeListener { _, checked ->
            if (!checked) magicAutoSequence = false
        }
        spellEffectToggle.setOnClickListener {
            if (spellEffectActive) {
                humSpellCastRuntime.finishCast()
                spellEffectActive = false
                spellEffectFrame = 0
            } else {
                beginSpellCastClock()
                spellEffectActive = true
                spellEffectFrame = 0
            }
            spellEffectToggle.text = if (spellEffectActive) "结束施法诊断" else "施法附着层：关闭"
            spellEffectFrameBar.isEnabled = !spellEffectActive
            spellAdvanceButton.isEnabled = spellEffectActive
            spellServerResultButton.isEnabled = spellEffectActive
            updateSpellEffectInfo()
            startAnimationLoop()
            glView.requestRender()
        }
        spellAdvanceButton.setOnClickListener {
            if (!spellEffectActive) return@setOnClickListener
            val event = humSpellCastRuntime.onActorTick(System.nanoTime() / 1_000_000L)
            applySpellClockEvent(event)
            updateSpellEffectInfo(
                when {
                    event.actorActionEnded -> "原动作结束"
                    event.actorFrameAdvanced -> "时钟推进"
                    else -> "等待帧间隔或服务端结果"
                }
            )
            event.launchMagicCode?.let {
                status.text = "施法发射门槛已触发（MagicCode=$it）；投射实体仍待独立接线"
            }
            glView.requestRender()
        }
        spellServerResultButton.setOnClickListener {
            if (!spellEffectActive) return@setOnClickListener
            val event = humSpellCastRuntime.onServerMagicResult(1, System.nanoTime() / 1_000_000L)
            updateSpellEffectInfo(if (event.launchMagicCode != null) "已触发" else "已收到码 1，等待施法帧")
            event.launchMagicCode?.let {
                status.text = "施法发射门槛已触发（MagicCode=$it）；投射实体仍待独立接线"
            }
            glView.requestRender()
        }
        spellEffectSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                spellEffectNumber = (position + 1).coerceIn(1, 90)
                val count = HumSpellEffectResolver.spellFrameCount(spellEffectNumber)
                spellEffectFrameBar.max = count - 1
                spellEffectFrame = 0
                spellEffectFrameBar.progress = 0
                if (spellEffectActive) beginSpellCastClock()
                updateSpellEffectInfo()
                glView.requestRender()
            }
        }
        spellEffectFrameBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                spellEffectFrame = progress
                val count = HumSpellEffectResolver.spellFrameCount(spellEffectNumber)
                updateSpellEffectInfo()
                glView.requestRender()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        bubbleShieldCheck.setOnCheckedChangeListener { _, checked ->
            humBubbleShieldRuntime.setShieldActive(checked)
            glView.requestRender()
            if ((activeGroup != null && player.isPlaying) || humEffectRuntime.hasActiveEffect ||
                hasActiveWingAnimation() || humBubbleShieldRuntime.hasActiveShield) startAnimationLoop()
            else stopAnimationLoop()
        }
        hitEffectButton.setOnClickListener {
            if (humEffectRuntime.snapshot().hitAction != null) {
                humEffectRuntime.finishHitAction()
                humBubbleShieldRuntime.finishStruck()
                hitEffectButton.text = "受击层测试"
            } else {
                humEffectRuntime.beginHitAction(HumActorEffectSceneBuilder.HitAction.POWER_HIT)
                humBubbleShieldRuntime.beginStruck(System.nanoTime() / 1_000_000L)
                humEffectRuntime.updateHitActionFrame(player.framePosition)
                hitEffectButton.text = "结束受击"
            }
            glView.requestRender()
            if ((activeGroup != null && player.isPlaying) || humEffectRuntime.hasActiveEffect ||
                hasActiveWingAnimation() || humBubbleShieldRuntime.hasActiveShield) startAnimationLoop()
            else stopAnimationLoop()
        }
        weaponBreakButton.setOnClickListener {
            humEffectRuntime.triggerWeaponBreak()
            glView.requestRender()
            startAnimationLoop()
        }
        wingFeatureSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (position in 0..3) {
                    wingEffectFeature = listOf(0, 1, 2, 50)[position]
                    glView.requestRender()
                    if (hasActiveWingAnimation()) startAnimationLoop()
                    else if (!humEffectRuntime.hasActiveEffect && !(activeGroup != null && player.isPlaying) &&
                        !humBubbleShieldRuntime.hasActiveShield) stopAnimationLoop()
                }
            }
        }
        wingMainSelfCheck.setOnCheckedChangeListener { _, checked ->
            wingIsMainSelf = checked
            glView.requestRender()
        }
        wingBlendCheck.setOnCheckedChangeListener { _, checked ->
            wingBlend = checked
            glView.requestRender()
        }
        wingBoFlagCheck.setOnCheckedChangeListener { _, checked ->
            wingBoFlag = checked
            glView.requestRender()
        }
        wingTargetCheck.setOnCheckedChangeListener { _, checked ->
            wingHasFocusOrMagicTarget = checked
            glView.requestRender()
        }
        actorSexSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("性别 0", "性别 1"))
        actorSexSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (!isUpdatingActorSpinners) {
                    actorSex = position.coerceIn(0, 1)
                    refreshActorOptions()
                    refreshActorLibraryBindings()
                    glView.requestRender()
                }
            }
        }
        actorDressSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (!isUpdatingActorSpinners) {
                    actorDress = actorDressValues.getOrElse(position) { 0 }
                    refreshActorLibraryBindings()
                    glView.requestRender()
                }
            }
        }
        actorWeaponSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (!isUpdatingActorSpinners) {
                    actorWeapon = actorWeaponValues.getOrElse(position) { 0 }
                    refreshActorLibraryBindings()
                    glView.requestRender()
                }
            }
        }
        actorHairSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (!isUpdatingActorSpinners) {
                    actorHairFeature = actorHairValues.getOrElse(position) { 0 }
                    glView.requestRender()
                }
            }
        }

        frameBar = SeekBar(this).apply { max = 0; isEnabled = false }
        root.addView(frameBar, LinearLayout.LayoutParams(-1, dp(42)))

        glView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(object : GLSurfaceView.Renderer {
                override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                    NativeSpriteBridge.nativeSurfaceCreated()
                    HumActorSceneRenderer.invalidate()
                    groupCache?.invalidate()
                }
                override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                    surfaceWidth = width.coerceAtLeast(1); surfaceHeight = height.coerceAtLeast(1)
                    NativeSpriteBridge.nativeSurfaceChanged(surfaceWidth, surfaceHeight)
                }
                override fun onDrawFrame(gl: GL10?) {
                    val renderNowMs = System.nanoTime() / 1_000_000L
                    MagicEntityManager.tick(renderNowMs)
                    DelphiFireGunTrailManager.tick(renderNowMs)
                    if (renderHumActor && humActorLibraryReady) {
                        // Preview one Hum actor using the selected source-counted appearance.
                        // selectedFrame is the semantic action's current frame (0..599),
                        // not a global frame number from an unrelated WIL library.
                        val baseScene = HumActorSceneBuilder.build(
                            HumActorSceneBuilder.Actor(
                                dress = actorDress,
                                sex = actorSex,
                                currentFrame = selectedFrame.coerceIn(0, 599),
                                weapon = actorWeapon,
                                hairFeature = actorHairFeature,
                                hairImageCount = humHairImageCount
                            ),
                            humActorLibraryIds
                        )
                        val wingScene = HumWingSceneBuilder.append(
                            base = baseScene,
                            input = HumWingSceneBuilder.Input(
                                effectFeature = wingEffectFeature,
                                direction = actorDirection,
                                currentFrame = selectedFrame.coerceIn(0, 599),
                                wingFrame = humWingRuntime.snapshot().frame,
                                actorFrameTimeMs = (activeGroup?.frameTimeMs ?: 200L).toInt().coerceAtLeast(1),
                                isMainSelf = wingIsMainSelf,
                                hasFocusOrMagicTarget = wingHasFocusOrMagicTarget,
                                blend = wingBlend,
                                boFlag = wingBoFlag
                            ),
                            libraryIds = humActorLibraryIds
                        )
                        val bubbleScene = HumBubbleShieldSceneBuilder.append(
                            base = wingScene,
                            input = humBubbleShieldRuntime.sceneInput(actorDirection),
                            libraryIds = humActorLibraryIds
                        )
                        val spellScene = if (spellEffectActive) {
                            HumSpellEffectSceneBuilder.append(
                                base = bubbleScene,
                                effectNumber = spellEffectNumber,
                                currentEffectFrame = if (spellEffectActive) humSpellCastRuntime.snapshot().currentEffectFrame else spellEffectFrame,
                                worldX = null,
                                worldY = null,
                                libraryIds = humActorLibraryIds
                            )
                        } else bubbleScene
                        val scene = HumActorEffectSceneBuilder.append(
                            base = spellScene,
                            input = humEffectRuntime.sceneInput(actorDirection),
                            libraryIds = humActorLibraryIds
                        )
                        if (!HumActorSceneRenderer.render(
                                scene, surfaceWidth / 2f, surfaceHeight / 2f
                            )
                        ) NativeSpriteBridge.nativeClear()
                    } else if (MagicEntityManager.getRenderList().isNotEmpty() || DelphiFireGunTrailManager.hasActiveEntities()) {
                        HumActorSceneRenderer.renderMagicOnly(
                            surfaceWidth / 2f, surfaceHeight / 2f
                        )
                    } else if (frameCount > 0) {
                        NativeSpriteBridge.nativeDecodeAndRender(
                            selectedFrame, surfaceWidth / 2f, surfaceHeight / 2f
                        )
                    } else NativeSpriteBridge.nativeClear()
                }
            })
            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
        root.addView(glView, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        librarySpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (!isUpdatingLibrarySpinner && position in libraries.indices) openLibrary(libraries[position])
            }
        }
        groupSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (!isUpdatingGroupSpinners && position in actionNames.indices) selectUiGroup()
            }
        }
        directionSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, (0..7).map { "方向 $it" })
        directionSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (!isUpdatingGroupSpinners && position in 0..7) {
                    actorDirection = position
                    if (hasDirectionalGroups) selectUiGroup()
                    glView.requestRender()
                }
            }
        }
        speedSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                player.speed = listOf(0.25f, 0.5f, 1f, 2f, 4f).getOrElse(position) { 1f }
            }
        }
        loopCheck.setOnCheckedChangeListener { _, checked -> player.loop = checked }
        autoNextCheck.setOnCheckedChangeListener { _, checked -> player.autoNext = checked }
        previous.setOnClickListener { moveActionGroup(-1) }
        next.setOnClickListener { moveActionGroup(1) }
        playButton.setOnClickListener {
            if (player.isPlaying) {
                player.pause()
                playButton.text = "播放"
                if (humEffectRuntime.hasActiveEffect) startAnimationLoop() else stopAnimationLoop()
            } else {
                if (!player.loop && player.group != null && player.framePosition >= player.group!!.frameIndices.lastIndex) player.reset()
                player.play()
                playButton.text = "暂停"
                startAnimationLoop()
            }
        }
        frameBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val group = activeGroup
                if (group == null) selectedFrame = progress
                else {
                    player.seekTo(progress)
                    selectedFrame = player.sourceFrameIndex ?: group.startIndex
                    humEffectRuntime.updateHitActionFrame(player.framePosition)
                }
                glView.requestRender()
                updateStatus()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
    }

    private fun refreshMagicDefinitions() {
        val definitions = MagicResourceLookup.listAll()
        magicDefSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            definitions.map { "${it.name}  [${it.wilAssetKey}]  #${it.magicId}" }
                .ifEmpty { listOf("没有已加载的 Magic 定义") }
        )
        magicPlayButton.isEnabled = definitions.isNotEmpty()
        magicDefSpinner.isEnabled = definitions.isNotEmpty()
        magicIniStatus.text = magicDbImportStatus ?: if (MagicResourceLookup.INI_VALIDATED) {
            "Magic.ini 已按原版格式核验"
        } else {
            "Magic.ini 未核验；当前技能定义可由已解析的服务端 Magic.DB 提供"
        }
        status.text = if (definitions.isEmpty()) "无已注册 Magic 定义" else "已注册 ${definitions.size} 条 Magic 定义（来源需逐条核对）"
    }

    private fun refreshActorLibraryBindings() {
        if (!humActorLibraryReady || libraries.isEmpty()) return
        val bodyKey = HumResourceLookup.body(actorDress, actorSex, selectedFrame.coerceIn(0, 599)).libraryKey
        val weaponKey = if (actorWeapon >= 2) {
            HumResourceLookup.weapon(actorWeapon, actorSex, selectedFrame.coerceIn(0, 599)).libraryKey
        } else null
        val externalKeys = setOf(bodyKey, weaponKey).filterNotNull()
            .filter { it.startsWith("HumExternal:") || it.startsWith("WeaponExternal:") }.toSet()
        if (externalKeys.isEmpty()) {
            glView.requestRender()
            return
        }
        val snapshot = libraries
        worker.execute {
            val opened = HumLibraryRegistry.ensureExternalOpen(snapshot, externalKeys)
            runOnUiThread {
                if (opened.isNotEmpty()) {
                    val merged = humActorLibraryIds.toMutableMap()
                    merged.putAll(opened)
                    humActorLibraryIds = merged
                }
                glView.requestRender()
                if (opened.size != externalKeys.size) {
                    status.text = "外部装备图库缺失或无法打开：${(externalKeys - opened.keys).joinToString()}"
                }
            }
        }
    }

    private fun refreshActorOptions() {
        val dressLimit = (humBodyImageCount / HumLibraryRegistry.HUMAN_FRAME).coerceAtMost(100)
        val builtInDresses = (0 until dressLimit)
            .filter { (it - actorSex) / 2 in 0 until 50 }
        val externalDresses = libraries.mapNotNull { library ->
            HumLibraryRegistry.externalFileIndex(library, "Human")
                ?.takeIf { it >= 50 }?.let { it * 2 + actorSex }
        }
        actorDressValues = (builtInDresses + externalDresses).distinct().sorted().ifEmpty { listOf(0) }
        val weaponLimit = (humWeaponImageCount / HumLibraryRegistry.HUMAN_FRAME).coerceAtMost(200)
        val builtInWeapons = (2 until weaponLimit)
            .filter { (it - actorSex) / 2 in 0 until 100 }
        val externalWeapons = libraries.mapNotNull { library ->
            HumLibraryRegistry.externalFileIndex(library, "Weapon")
                ?.takeIf { it >= 100 }?.let { it * 2 + actorSex }
        }
        actorWeaponValues = (listOf(0) + builtInWeapons + externalWeapons).distinct().sorted()
        val hairLimit = humHairImageCount / HumLibraryRegistry.HUMAN_FRAME / 2
        actorHairValues = (0 until hairLimit).toList().ifEmpty { listOf(0) }

        if (actorDress !in actorDressValues) actorDress = actorDressValues.first()
        if (actorWeapon !in actorWeaponValues) actorWeapon = 0
        if (actorHairFeature !in actorHairValues) actorHairFeature = 0

        isUpdatingActorSpinners = true
        actorDressSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            actorDressValues.map {
                val fileIndex = (it - actorSex) / 2
                if (fileIndex >= 50) "衣服 $it (外部$fileIndex)" else "衣服 $it"
            })
        actorWeaponSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            actorWeaponValues.map {
                val fileIndex = (it - actorSex) / 2
                when {
                    it == 0 -> "无武器"
                    fileIndex >= 100 -> "武器 $it (外部$fileIndex)"
                    else -> "武器 $it"
                }
            })
        actorHairSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            actorHairValues.map { if (it == 0) "无头发" else "发型 $it" })
        actorDressSpinner.setSelection(actorDressValues.indexOf(actorDress).coerceAtLeast(0))
        actorWeaponSpinner.setSelection(actorWeaponValues.indexOf(actorWeapon).coerceAtLeast(0))
        actorHairSpinner.setSelection(actorHairValues.indexOf(actorHairFeature).coerceAtLeast(0))
        actorSexSpinner.setSelection(actorSex)
        isUpdatingActorSpinners = false
        refreshActorLibraryBindings()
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
        if ((activeGroup != null && player.isPlaying && !spellEffectActive) || humEffectRuntime.hasActiveEffect ||
            hasActiveWingAnimation() || humBubbleShieldRuntime.hasActiveShield || hasActiveSpellActorClock() ||
            MagicEntityManager.getRenderList().isNotEmpty() || DelphiFireGunTrailManager.hasActiveEntities() || magicAutoSequence) {
            startAnimationLoop()
        }
    }

    override fun onPause() {
        stopAnimationLoop()
        if (::glView.isInitialized) glView.onPause()
        super.onPause()
    }

    private fun scanLibraries() {
        if (isScanningLibraries) return
        isScanningLibraries = true
        status.text = "正在扫描 WIL/WIX 配对…"
        worker.execute {
            val result = runCatching { AssetFileManager().scanLibraries() }
            val found = result.getOrNull()
            val humSet = found?.let { HumLibraryRegistry.ensureOpen(it) }
            runOnUiThread {
                isScanningLibraries = false
                if (result.isFailure) {
                    status.text = "扫描素材目录失败：${result.exceptionOrNull()?.message ?: "未知错误"}"
                    return@runOnUiThread
                }
                val scanned = found ?: emptyList()
                humActorLibraryReady = humSet?.ready == true
                humActorLibraryIds = humSet?.libraryIds ?: emptyMap()
                humHairImageCount = humSet?.hairImageCount ?: 0
                humBodyImageCount = humSet?.bodyImageCount ?: 0
                humWeaponImageCount = humSet?.weaponImageCount ?: 0
                humBodyLibraryPath = humSet?.bodyLibraryPath
                pendingRestore?.let { state ->
                    actorSex = state.getInt("restore_actor_sex", actorSex).coerceIn(0, 1)
                    actorDress = state.getInt("restore_actor_dress", actorDress)
                    actorWeapon = state.getInt("restore_actor_weapon", actorWeapon)
                    actorHairFeature = state.getInt("restore_actor_hair", actorHairFeature)
                }
                libraries = scanned
                isUpdatingLibrarySpinner = true
                librarySpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
                    scanned.map { "${it.name}  (${it.wil.parentFile?.name ?: ""})" })
                val restorePath = pendingRestore?.getString("restore_library")
                val restoreIndex = scanned.indexOfFirst { it.wil.absolutePath == restorePath }
                if (restoreIndex >= 0) librarySpinner.setSelection(restoreIndex)
                isUpdatingLibrarySpinner = false
                if (scanned.isEmpty()) status.text = "未找到配对的 WIL/WIX；检查 mir2/Data 目录及全部文件访问授权"
                else {
                    if (humSet?.ready != true) {
                        status.text = "素材已扫描；Hum 组合模式未启用：${humSet?.error ?: "Data图库不可用"}"
                    }
                    librarySpinner.selectedItemPosition.takeIf { it in scanned.indices }?.let { openLibrary(scanned[it]) }
                }
            }
        }
    }

    private fun openLibrary(library: WilLibrary) {
        stopAnimationLoop()
        renderHumActor = false
        actorRow.visibility = android.view.View.GONE
        effectRow.visibility = android.view.View.GONE
        wingRow.visibility = android.view.View.GONE
        bubbleShieldRow.visibility = android.view.View.GONE
        spellEffectRow.visibility = android.view.View.GONE
        spellEffectFrameBar.visibility = android.view.View.GONE
        spellEventRow.visibility = android.view.View.GONE
        humSpellCastRuntime.reset()
        spellEffectActive = false
        spellEffectToggle.text = "施法附着层：关闭"
        spellEffectFrameBar.isEnabled = true
        spellAdvanceButton.isEnabled = false
        spellServerResultButton.isEnabled = false
        humBubbleShieldRuntime.reset()
        bubbleShieldCheck.isChecked = false
        wingEffectFeature = 0
        wingFeatureSpinner.setSelection(0)
        humEffectRuntime.reset()
        hitEffectButton.text = "受击层测试"
        val oldCache = groupCache
        groupCache = null
        glView.queueEvent {
            oldCache?.clear()
            HumActorSceneRenderer.invalidate()
            NativeSpriteBridge.nativeResetTextures()
        }
        activeGroup = null
        selectedGroupIndex = -1
        player.pause()
        playButton.isEnabled = false
        status.text = "正在验证 ${library.name}…"
        worker.execute {
            val ok = NativeSpriteBridge.nativeOpen(library.wil.absolutePath, library.wix.absolutePath)
            val count = if (ok) NativeSpriteBridge.nativeImageCount() else 0
            val error = if (ok) "" else NativeSpriteBridge.nativeLastError()
            val isHumLibrary = library.name.equals("Hum", ignoreCase = true)
            val actorReady = ok && isHumLibrary &&
                humActorLibraryReady &&
                library.wil.absolutePath == humBodyLibraryPath
            runOnUiThread {
                renderHumActor = isHumLibrary && actorReady
                actorRow.visibility = if (renderHumActor) android.view.View.VISIBLE else android.view.View.GONE
                effectRow.visibility = if (renderHumActor) android.view.View.VISIBLE else android.view.View.GONE
                wingRow.visibility = if (renderHumActor) android.view.View.VISIBLE else android.view.View.GONE
                bubbleShieldRow.visibility = if (renderHumActor) android.view.View.VISIBLE else android.view.View.GONE
                spellEffectRow.visibility = if (renderHumActor) android.view.View.VISIBLE else android.view.View.GONE
                spellEffectFrameBar.visibility = if (renderHumActor) android.view.View.VISIBLE else android.view.View.GONE
                spellEventRow.visibility = if (renderHumActor) android.view.View.VISIBLE else android.view.View.GONE
                wingFeatureSpinner.isEnabled = renderHumActor
                if (renderHumActor) {
                    humWingRuntime.seed(System.nanoTime() / 1_000_000L)
                    humBubbleShieldRuntime.seed(System.nanoTime() / 1_000_000L)
                    refreshActorOptions()
                } else {
                    wingEffectFeature = 0
                    wingFeatureSpinner.setSelection(0)
                }
                frameCount = count
                selectedFrame = 0
                val configuredGroups = if (library.name.equals("Hum", ignoreCase = true)) {
                    HumanActionTable.buildAnimGroups(library.name + ".wil")
                } else {
                    OriginalAnimConfig.groupsForLibrary(library.name + ".wil")
                }
                groupDefs = if (ok) configuredGroups.filter {
                    it.startIndex >= 0 && it.frameCount > 0 &&
                        it.startIndex.toLong() + it.frameCount <= count.toLong()
                } else emptyList()
                val groupSnapshot = groupDefs
                groupCache = GroupWindowCache(
                    preload = { index ->
                        groupSnapshot.getOrNull(index)?.let { NativeSpriteBridge.nativePreloadFrames(it.indices.toIntArray()) } ?: false
                    },
                    release = { index ->
                        groupSnapshot.getOrNull(index)?.let { NativeSpriteBridge.nativeReleaseFrames(it.indices.toIntArray()) }
                    }
                ).also { it.setGroupCount(groupSnapshot.size) }
                hasDirectionalGroups = groupDefs.any { it.direction != null }
                actionNames = ActionGroupSelection.actionNames(groupDefs)
                isUpdatingGroupSpinners = true
                groupSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, actionNames)
                groupSpinner.isEnabled = actionNames.isNotEmpty()
                directionSpinner.visibility = if (hasDirectionalGroups) android.view.View.VISIBLE else android.view.View.GONE
                directionSpinner.isEnabled = hasDirectionalGroups
                directionSpinner.setSelection(0)
                isUpdatingGroupSpinners = false
                frameBar.max = (count - 1).coerceAtLeast(0)
                val restore = pendingRestore
                if (restore != null && restore.getString("restore_library") == library.wil.absolutePath) {
                    val restoreGroup = restore.getInt("restore_group", -1)
                    if (restoreGroup in groupDefs.indices) {
                        val restored = groupDefs[restoreGroup]
                        val actionName = if (hasDirectionalGroups) restored.name.substringBeforeLast(" 方向") else restored.name
                        isUpdatingGroupSpinners = true
                        groupSpinner.setSelection(actionNames.indexOf(actionName).coerceAtLeast(0))
                        restored.direction?.let { directionSpinner.setSelection(it) }
                        isUpdatingGroupSpinners = false
                        if (selectedGroupIndex != restoreGroup) selectGroup(restored)
                        val restoreFrame = restore.getInt("restore_frame", 0)
                            .coerceIn(0, groupDefs[restoreGroup].frameCount - 1)
                        player.seekTo(restoreFrame)
                        selectedFrame = player.sourceFrameIndex ?: groupDefs[restoreGroup].startIndex
                        frameBar.progress = restoreFrame
                    }
                    speedSpinner.setSelection(restore.getInt("restore_speed", 2).coerceIn(0, 4))
                    loopCheck.isChecked = restore.getBoolean("restore_loop", false)
                    autoNextCheck.isChecked = restore.getBoolean("restore_auto", false)
                    if (restore.getBoolean("restore_playing", false) && activeGroup != null) {
                        player.play()
                        playButton.text = "暂停"
                        startAnimationLoop()
                    } else {
                        player.pause()
                        playButton.text = "播放"
                        stopAnimationLoop()
                    }
                    pendingRestore = null
                }
                frameBar.isEnabled = count > 0
                frameBar.progress = if (activeGroup != null) player.framePosition else 0
                playButton.isEnabled = groupDefs.isNotEmpty()
                glView.requestRender()
                status.text = when {
                    !ok -> "加载失败：$error"
                    groupDefs.isEmpty() -> "${library.name}: $count 帧（未配置动作组，索引调试模式）"
                    else -> "${library.name}: $count 帧，已载入 ${groupDefs.size} 个已配置动作组" +
                        if (isHumLibrary && !actorReady) "；角色组合渲染未启用（角色图库未成功打开或路径冲突）" else ""
                }
                if (!ok) Toast.makeText(this, error, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun selectUiGroup() {
        val action = actionNames.getOrNull(groupSpinner.selectedItemPosition) ?: return
        val direction = if (hasDirectionalGroups) directionSpinner.selectedItemPosition else null
        val group = ActionGroupSelection.findGroup(groupDefs, action, direction) ?: return
        if (groupDefs.indexOf(group) != selectedGroupIndex) selectGroup(group)
    }

    private fun selectGroup(group: AnimGroupDef) {
        humEffectRuntime.finishHitAction()
        humBubbleShieldRuntime.finishStruck()
        hitEffectButton.text = "受击层测试"
        activeGroup = group
        val groupIndex = groupDefs.indexOf(group)
        selectedGroupIndex = groupIndex
        if (groupIndex >= 0) glView.queueEvent { groupCache?.moveTo(groupIndex) }
        player.select(group.toPlayerGroup(), true)
        loopCheck.isChecked = group.loop
        frameBar.max = (group.frameCount - 1).coerceAtLeast(0)
        frameBar.progress = 0
        selectedFrame = group.startIndex
        playButton.isEnabled = true
        playButton.text = "暂停"
        glView.requestRender()
        updateStatus()
        startAnimationLoop()
    }

    private fun moveActionGroup(direction: Int) {
        if (actionNames.isEmpty() || direction == 0) return
        val current = groupSpinner.selectedItemPosition.coerceIn(0, actionNames.lastIndex)
        val next = if (direction < 0) {
            ActionGroupSelection.previousActionIndex(actionNames, activeGroup, hasDirectionalGroups)
        } else {
            ActionGroupSelection.nextActionIndex(actionNames, activeGroup, hasDirectionalGroups)
        } ?: return
        if (next != current) groupSpinner.setSelection(next)
    }

    private fun advanceGroup() {
        if (actionNames.isEmpty()) return
        val next = ActionGroupSelection.nextActionIndex(actionNames, activeGroup, hasDirectionalGroups) ?: return
        groupSpinner.setSelection(next)
    }

    private fun stepFrame(direction: Int) {
        val group = activeGroup ?: return
        if (direction < 0) player.stepBack() else player.stepForward()
        selectedFrame = player.sourceFrameIndex ?: group.startIndex
        humEffectRuntime.updateHitActionFrame(player.framePosition)
        frameBar.progress = player.framePosition
        glView.requestRender()
        updateStatus()
    }

    private fun beginSpellCastClock() {
        val group = activeGroup
        val startFrame = player.framePosition
        val endFrame = player.group?.frameIndices?.lastIndex?.coerceAtLeast(startFrame)
            ?: (startFrame + HumSpellEffectResolver.spellFrameCount(spellEffectNumber))
        // Delphi Actor.pas halves ActSpell.ftime for EffectNumber 26 before
        // the actor clock applies the preview playback-speed multiplier.
        val sourceFrameTimeMs = group?.frameTimeMs ?: 200L
        val spellFrameTimeMs = if (spellEffectNumber == 26) sourceFrameTimeMs / 2L
            else sourceFrameTimeMs
        val frameIntervalMs = (spellFrameTimeMs / player.speed).toLong().coerceAtLeast(1L)
        humSpellCastRuntime.beginCast(
            effectNumber = spellEffectNumber,
            actorStartFrame = startFrame,
            actorEndFrame = endFrame,
            frameIntervalMs = frameIntervalMs,
            nowMs = System.nanoTime() / 1_000_000L,
            isMainSelf = true
        )
    }

    private fun applySpellClockEvent(event: HumSpellCastRuntime.Event) {
        if (event.actorFrameAdvanced) syncSpellActorCursor(event.snapshot)
        if (event.actorActionEnded) {
            spellEffectActive = false
            player.pause()
            playButton.text = "播放"
            spellEffectToggle.text = "施法附着层：关闭"
            spellEffectFrameBar.isEnabled = true
            spellAdvanceButton.isEnabled = false
            spellServerResultButton.isEnabled = false
        }
        glView.requestRender()
    }

    private fun syncSpellActorCursor(snapshot: HumSpellCastRuntime.Snapshot) {
        if (snapshot.currentActorFrame < 0) return
        player.seekTo(snapshot.currentActorFrame)
        selectedFrame = player.sourceFrameIndex ?: selectedFrame
        frameBar.progress = player.framePosition
        spellEffectFrame = snapshot.currentEffectFrame
        spellEffectFrameBar.progress = spellEffectFrame
        humEffectRuntime.updateHitActionFrame(player.framePosition)
    }

    private fun updateSpellEffectInfo(eventStatus: String? = null) {
        val snapshot = humSpellCastRuntime.snapshot()
        val count = if (snapshot.active) snapshot.spellFrameCount
            else HumSpellEffectResolver.spellFrameCount(spellEffectNumber)
        val frame = if (snapshot.active) snapshot.currentEffectFrame else spellEffectFrame
        val coordinateHint = if (spellEffectNumber in 81..82) " 需坐标" else ""
        val eventHint = eventStatus?.let { " · $it" }
            ?: if (snapshot.serverMagicCode > 0) " · 已收码" else ""
        spellEffectInfo.text = "帧 $frame/$count$coordinateHint$eventHint"
    }

    private fun updateStatus() {
        val group = activeGroup
        status.text = if (group == null) {
            "索引帧 $selectedFrame / ${(frameCount - 1).coerceAtLeast(0)}"
        } else {
            "${group.name}  帧 ${player.framePosition + 1}/${group.frameCount}  索引 $selectedFrame"
        }
    }

    private fun startAnimationLoop() {
        val needsFrame = (activeGroup != null && player.isPlaying && !spellEffectActive) || humEffectRuntime.hasActiveEffect ||
            hasActiveWingAnimation() || humBubbleShieldRuntime.hasActiveShield || hasActiveSpellActorClock() ||
            MagicEntityManager.getRenderList().isNotEmpty() || DelphiFireGunTrailManager.hasActiveEntities() || magicAutoSequence
        if (frameLoopActive || !needsFrame) return
        frameLoopActive = true
        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun hasActiveWingAnimation(): Boolean {
        if (!renderHumActor || wingEffectFeature <= 0) return false
        val frame = selectedFrame.coerceIn(0, 599)
        return if (wingEffectFeature == 50) frame <= 536 else frame < 64
    }

    private fun hasActiveSpellActorClock(): Boolean {
        if (!spellEffectActive) return false
        val snapshot = humSpellCastRuntime.snapshot()
        return snapshot.active && snapshot.currentActorFrame < snapshot.actorEndFrame
    }

    private fun stopAnimationLoop() {
        if (!frameLoopActive) return
        frameLoopActive = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!frameLoopActive) return
        val group = activeGroup
        // During a source-clock cast, the Hum action cursor is advanced only
        // by HumSpellCastRuntime. Do not let the preview player's independent
        // clock drift ahead while the Delphi server-result gate is holding.
        if (!spellEffectActive && player.isPlaying && group != null) {
            player.tick(frameTimeNanos)
            selectedFrame = player.sourceFrameIndex ?: group.startIndex
            frameBar.progress = player.framePosition
            humEffectRuntime.updateHitActionFrame(player.framePosition)
            if (!player.isPlaying) {
                humEffectRuntime.finishHitAction()
                humBubbleShieldRuntime.finishStruck()
                hitEffectButton.text = "受击层测试"
            }
        }
        val nowMs = frameTimeNanos / 1_000_000L
        if (magicAutoSequence && MagicEntityManager.getRenderList().isEmpty()) {
            val definitions = MagicResourceLookup.listAll()
            if (magicAutoNextIndex < definitions.size) {
                val nextDef = definitions[magicAutoNextIndex]
                val assetStatus = HumLibraryRegistry.magicAssetStatus(nextDef.wilAssetKey)
                if (assetStatus != "可用") {
                    magicAutoSequence = false
                    magicAutoCheck.isChecked = false
                    val message = "自动播放已停止：\${nextDef.name} 所需图库不可用：\$assetStatus"
                    status.text = message
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                } else {
                    magicAutoNextIndex++
                    MagicEntityManager.createMagic(nextDef.magicId, surfaceWidth / 2, surfaceHeight / 2)
                    magicDefSpinner.setSelection(magicAutoNextIndex - 1)
                    glView.requestRender()
                }
            } else {
                magicAutoSequence = false
                magicAutoCheck.isChecked = false
            }
        }
        if (spellEffectActive) {
            val spellEvent = humSpellCastRuntime.onActorTick(nowMs)
            spellEffectFrame = spellEvent.snapshot.currentEffectFrame
            // Keep actor frame and attached-overlay lifecycle aligned with
            // Delphi Run: after the inclusive action end, m_boUseMagic clears.
            applySpellClockEvent(spellEvent)
            if (spellEvent.actorFrameAdvanced || spellEvent.actorActionEnded) {
                updateSpellEffectInfo(if (spellEvent.actorActionEnded) "原动作结束" else null)
            }
            spellEvent.launchMagicCode?.let {
                status.text = "原版施法门槛触发（MagicCode=$it）；投射实体仍待独立接线"
            }
        }
        humEffectRuntime.tick(nowMs)
        if (renderHumActor) humBubbleShieldRuntime.tick(nowMs)
        if (wingEffectFeature > 0 && renderHumActor) {
            humWingRuntime.tick(
                effectFeature = wingEffectFeature,
                actorFrame = selectedFrame.coerceIn(0, 599),
                actorFrameTimeMs = (group?.frameTimeMs ?: 200L).toInt().coerceAtLeast(1),
                nowMs = nowMs
            )
        }
        glView.requestRender()
        val renderWarning = HumActorSceneRenderer.lastMagicRenderWarning
        if (renderWarning == null) {
            lastMagicRenderWarningShown = null
        } else if (renderWarning != lastMagicRenderWarningShown) {
            lastMagicRenderWarningShown = renderWarning
            Toast.makeText(this, renderWarning, Toast.LENGTH_LONG).show()
        }
        updateStatus()
        if ((activeGroup != null && player.isPlaying && !spellEffectActive) || humEffectRuntime.hasActiveEffect ||
            hasActiveWingAnimation() || humBubbleShieldRuntime.hasActiveShield || hasActiveSpellActorClock() ||
            MagicEntityManager.getRenderList().isNotEmpty() || DelphiFireGunTrailManager.hasActiveEntities() || magicAutoSequence) {
            Choreographer.getInstance().postFrameCallback(this)
        } else {
            frameLoopActive = false
        }
        if (!player.isPlaying) playButton.text = "播放"
    }

    @Deprecated("Use the document picker result for Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != requestMagicDbFile || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Some document providers grant only a temporary read permission.
        }
        status.text = "正在读取 Magic.DB…"
        worker.execute {
            try {
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalArgumentException("无法打开所选文件")
                val table = ParadoxMagicDbReader.read(bytes)
                val records = table.toServerMagicRecords()
                val duplicateIds = records.groupingBy { it.magicId }.eachCount()
                    .filterValues { it > 1 }.keys.sorted()
                runOnUiThread {
                    val resolved = MagicResourceLookup.replaceFromServerRecords(records)
                    importedServerMagicRecords = records
                    magicDbImportStatus =
                        "Magic.DB 已载入：${records.size} 条 / ${table.fields.size} 字段；" +
                        "已接入 ${resolved} 条可核验固定位置动画；" +
                        "数据库重复 MagID ${duplicateIds.size} 组均保留原始行"
                    refreshMagicDefinitions()
                    status.text = "技能动画候选已接入：${resolved} 条；未核验效果不会生成动画"
                    Toast.makeText(this, magicIniStatus.text, Toast.LENGTH_LONG).show()
                }
            } catch (error: Exception) {
                runOnUiThread {
                    magicDbImportStatus = "Magic.DB 导入失败：${error.message}"
                    magicIniStatus.text = magicDbImportStatus
                    status.text = magicDbImportStatus
                    Toast.makeText(this, status.text, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onDestroy() {
        stopAnimationLoop()
        worker.shutdownNow()
        super.onDestroy()
    }

}
