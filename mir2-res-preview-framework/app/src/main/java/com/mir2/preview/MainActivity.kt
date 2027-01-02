package com.mir2.preview

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.util.Log
import android.provider.Settings
import android.net.Uri
import android.view.Choreographer
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ScrollView
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private data class LibraryPair(val name: String, val wil: File, val wix: File)
    private data class HumMode(val label: String, val action: HumAction, val spec: ActionFrameSpec) {
        val frameCount: Int get() = spec.frameCount
        val frameTimeMs: Long get() = spec.frameTimeMs
    }

    private val humModes = MirActionResolver.allActions.map { resolved ->
        val sourceLabel = when (resolved.spec.source) {
            ActionSource.ANDROID_PORT_SOURCE -> "十周年 Android移植端源码"
            ActionSource.ORIGINAL_CLIENT_SOURCE -> "原版客户端仓库源码"
            ActionSource.AUXILIARY_REFERENCE_SOURCE -> "辅助参照源码（版本未核验）"
        }
        val timingLabel = if (resolved.spec.requiresCharacterLevel) "等级决定时长" else "${resolved.spec.frameTimeMs}ms"
        HumMode(
            "${resolved.action.label} · ${resolved.spec.frameCount}帧 · $timingLabel · $sourceLabel",
            resolved.action,
            resolved.spec
        )
    }
    private val directionNames = listOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")

    private lateinit var status: TextView
    private lateinit var selector: Spinner
    private lateinit var entitySelector: Spinner
    private lateinit var entityControls: LinearLayout
    private lateinit var previousEntityButton: Button
    private lateinit var nextEntityButton: Button
    private lateinit var actionModeSelector: Spinner
    private lateinit var directionSelector: Spinner
    private lateinit var actionControls: LinearLayout
    private lateinit var humLevelControls: LinearLayout
    private lateinit var humLevelInput: EditText
    private lateinit var appearanceControls: LinearLayout
    private lateinit var dressSelector: Spinner
    private lateinit var hairStyleSelector: Spinner
    private lateinit var sexSelector: Spinner
    private lateinit var weaponControls: LinearLayout
    private lateinit var weaponFeatureSelector: Spinner
    private lateinit var monsterActionControls: LinearLayout
    private lateinit var monsterDirectionControls: LinearLayout
    private lateinit var monsterActionSelector: Spinner
    private lateinit var monsterServerDirectionSelector: Spinner
    private lateinit var playMonsterActionButton: Button
    private lateinit var magicEffectControls: LinearLayout
    private lateinit var magicEffectType0Button: Button
    private lateinit var magicEffectType1Button: Button
    private lateinit var magicEffectType2Button: Button
    private lateinit var magicEffectType3Button: Button
    private lateinit var frameStatus: TextView
    private lateinit var playbackSpeedLabel: TextView
    private lateinit var preview: SwappyFrameView
    private lateinit var previousButton: Button
    private lateinit var nextButton: Button
    private lateinit var playButton: Button

    private var libraries: List<LibraryPair> = emptyList()
    private val frameCache = BitmapFrameCache()
    private val wilLibraryHandleCache = WilLibraryHandleCache(maxOpenLibraries = 4)
    private var monsterEntities: List<EntityItem> = emptyList()
    private var selectedEntityIndex = -1
    private var selectedLibrary = -1
    private var selectedFrame = 0
    private var selectedFrameCount = 0
    @Volatile private var currentLoadSequence = 0
    // One decode may be active and only the newest pending frame is retained.
    // A single-thread executor with its default unbounded queue can accumulate
    // stale animation frames when disk decoding falls behind the display clock.
    private val frameDecodeExecutor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(1),
        { task -> Thread(task, "mir2-frame-decode").apply { isDaemon = true } },
        ThreadPoolExecutor.DiscardOldestPolicy()
    )
    private var dbInspectSequence = 0
    private var suppressSelection = false
    private var suppressActionSelection = false
    private var suppressEntitySelection = false
    private var permissionRequestLaunched = false
    private var dressFeatureOptions: List<Int> = emptyList()
    private var humBodyLibraryPairs: Map<Int, LibraryPair> = emptyMap()
    private var humBodyCompleteFrameGroups: Map<Int, Set<Int>> = emptyMap()
    private var humBodyInspectSequence = 0
    private var hairStyleCount = 0
    private var hairInspectSequence = 0
    private var weaponFeatureOptions: List<Int> = emptyList()
    private var weaponLibraryPairs: Map<Int, LibraryPair> = emptyMap()
    private var weaponCompleteFrameGroups: Map<Int, Set<Int>> = emptyMap()
    private var weaponInspectSequence = 0
    private var suppressWeaponSelection = false
    private var suppressAppearanceSelection = false

    private var humModeIndex = 0
    private var humDirection = 0
    private var humFrameIndex = 0
    private var humFrameStartedAt = 0L
    private var humPlaybackFrameTimeMs = 0L
    private var humPlaying = false
    // Coalesce animation decode requests so slow WIL reads cannot starve rendering.
    private var humDecodeInFlight = false
    private var pendingHumFrame: Int? = null
    private var humDecodeRequestId = 0
    private var magicPlaying = false
    private var monsterPlaying = false
    private var monsterEffectPlaying = false
    private var activeMonsterDeathEffect: MagicEntity? = null
    private var activeMonsterDeathEffectPair: LibraryPair? = null
    private var lastMonsterEffectFrameIndex = -1
    private var lastMagicFrameIndex = -1
    private var lastMonsterFrameIndex = -1
    private var monsterActionChoices: List<MonsterAction> = emptyList()
    private var selectedMonsterLibraryPair: LibraryPair? = null
    private var monsterFrameStart = 0
    private var monsterFrameCount = 0
    private var monsterFrameTimeMs = 0L
    private var monsterBaseFrameTimeMs = 0L
    private var playbackSpeed = 1.0f
    private val playbackSpeedSteps = listOf(0.5f, 1.0f, 1.5f, 2.0f, 4.0f)
    private var playbackSpeedStepIndex = 1
    private var previewScale = 1.0f
    private var monsterStartedAt = 0L
    private var monsterLibraryFrameCount = 0
    private var monsterAssetInspectSequence = 0
    private val previewClientState = PreviewClientState()
    private val localNetBus = LocalNetBus { command, nowMs ->
        previewClientState.receive(command, nowMs)
    }
    private val gameScheduler = GameScheduler { command ->
        localNetBus.send(command, SystemClock.uptimeMillis())
    }

    private val animationCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val now = SystemClock.uptimeMillis()
            if (magicPlaying) {
                val current = previewClientState.activeMagicFramesAt(now, playbackSpeed).lastOrNull()
                if (current == null) {
                    magicPlaying = false
                    lastMagicFrameIndex = -1
                    if (!humPlaying && !monsterPlaying && !monsterEffectPlaying) {
                        Choreographer.getInstance().removeFrameCallback(this)
                        showFrame(selectedFrame)
                        return
                    }
                } else {
                    if (current.frameIndex != lastMagicFrameIndex) {
                        lastMagicFrameIndex = current.frameIndex
                        renderFixedMagicFrame(current.entity.spec, current.frameIndex)
                    }
                    Choreographer.getInstance().postFrameCallback(this)
                    return
                }
            }
            if (monsterPlaying || monsterEffectPlaying) {
                var shouldRender = false
                var bodyFrame = lastMonsterFrameIndex
                var effectFrame: Int? = lastMonsterEffectFrameIndex.takeIf { it >= 0 }

                if (monsterPlaying) {
                    if (lastMonsterFrameIndex < monsterFrameStart) {
                        lastMonsterFrameIndex = monsterFrameStart
                        bodyFrame = monsterFrameStart
                        shouldRender = true
                    } else if (monsterFrameTimeMs <= 0L) {
                        // Original ActDeath rows with frame=1, ftime=0 are one-tick poses.
                        monsterPlaying = false
                    } else if (OriginalFrameClock.isFrameDue(now, monsterStartedAt, monsterFrameTimeMs)) {
                        monsterStartedAt = now
                        val nextFrame = lastMonsterFrameIndex + 1
                        if (nextFrame >= monsterFrameStart + monsterFrameCount) {
                            // The last body frame remains visible while a longer
                            // actor-owned death overlay (e.g. FlyingSpider) completes.
                            monsterPlaying = false
                        } else {
                            lastMonsterFrameIndex = nextFrame
                            bodyFrame = nextFrame
                            shouldRender = true
                        }
                    }
                }

                if (monsterEffectPlaying) {
                    val nextEffectFrame = activeMonsterDeathEffect?.frameIndexAt(now, playbackSpeed)
                    if (nextEffectFrame == null) {
                        monsterEffectPlaying = false
                        activeMonsterDeathEffect = null
                        activeMonsterDeathEffectPair = null
                        lastMonsterEffectFrameIndex = -1
                        effectFrame = null
                        shouldRender = true
                    } else if (nextEffectFrame != lastMonsterEffectFrameIndex) {
                        lastMonsterEffectFrameIndex = nextEffectFrame
                        effectFrame = nextEffectFrame
                        shouldRender = true
                    }
                }

                if (shouldRender && bodyFrame >= monsterFrameStart) {
                    renderMonsterFrame(bodyFrame, effectFrame)
                }
                if (!monsterPlaying && !monsterEffectPlaying) {
                    if (!humPlaying && !magicPlaying) {
                        Choreographer.getInstance().removeFrameCallback(this)
                        return
                    }
                } else {
                    Choreographer.getInstance().postFrameCallback(this)
                    return
                }
            }
            if (!humPlaying) return
            val mode = humModes[humModeIndex]
            if (mode.spec.source == ActionSource.ANDROID_PORT_SOURCE) {
                // Match MirMapRenderer.drawPlayer(): retain the previous tick and
                // advance every complete interval, including missed render callbacks.
                val steps = PortFrameClock.stepsDue(now, humFrameStartedAt, humPlaybackFrameTimeMs)
                if (steps > 0L) {
                    val next = humFrameIndex.toLong() + steps
                    humFrameIndex = if (mode.spec.loops) {
                        (next % mode.frameCount).toInt()
                    } else {
                        next.coerceAtMost((mode.frameCount - 1).toLong()).toInt()
                    }
                    humFrameStartedAt += steps * humPlaybackFrameTimeMs
                    renderHumFrame(humFrameIndex)
                    if (!mode.spec.loops && next >= mode.frameCount) {
                        humPlaying = false
                        playButton.text = "播放"
                        if (!magicPlaying && !monsterPlaying && !monsterEffectPlaying) Choreographer.getInstance().removeFrameCallback(this)
                        return
                    }
                }
            } else if (OriginalFrameClock.isFrameDue(now, humFrameStartedAt, humPlaybackFrameTimeMs)) {
                // Original Actor.Run advances one frame per elapsed action tick.
                humFrameStartedAt = now
                val next = humFrameIndex + 1
                if (next >= mode.frameCount && !mode.spec.loops) {
                    humFrameIndex = mode.frameCount - 1
                    renderHumFrame(humFrameIndex)
                    humPlaying = false
                    playButton.text = "播放"
                    if (!magicPlaying && !monsterPlaying && !monsterEffectPlaying) Choreographer.getInstance().removeFrameCallback(this)
                    return
                }
                humFrameIndex = if (mode.spec.loops) next % mode.frameCount else next
                renderHumFrame(humFrameIndex)
            }
            // Choreographer only schedules redraw opportunities. Frame index is computed
            // from elapsed action time, never from callback count or display refresh count.
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val dataDirectory: File get() = File("/storage/emulated/0/mir2/Data")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    override fun onPause() {
        stopHumPlayback()
        stopMagicPlayback()
        stopMonsterPlayback()
        super.onPause()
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

    private fun stylePreviewButton(button: Button) {
        button.isAllCaps = false
        button.textSize = 13f
        button.setTextColor(0xffffffff.toInt())
        button.minimumHeight = 44
        button.minHeight = 44
        button.minimumWidth = 0
        button.minWidth = 0
        button.setPadding(6, 4, 6, 4)
        button.background = GradientDrawable().apply {
            setColor(0xff514638.toInt())
            cornerRadius = 8f
            setStroke(1, 0xffc9b58e.toInt())
        }
    }

    private fun buildUi() {
        fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
        window.statusBarColor = 0xff171512.toInt()
        window.navigationBarColor = 0xff171512.toInt()
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(2))
            setBackgroundColor(0xff171512.toInt())
        }
        val title = TextView(this).apply {
            text = "Mir2 十周年素材预览器"
            textSize = 21f
            setTextColor(0xffffdfaa.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        page.addView(title, LinearLayout.LayoutParams(-1, dp(48)))

        status = TextView(this).apply {
            text = "正在检查 /storage/emulated/0/mir2/Data"
            textSize = 12f
            maxLines = 3
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(0xffd4d0c8.toInt())
            setPadding(dp(0), dp(4), dp(0), dp(6))
        }
        page.addView(status, LinearLayout.LayoutParams(-1, -2))

        val speedControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        playbackSpeedLabel = TextView(this).apply {
            text = "播放速度 1.00×"
            textSize = 14f
            setTextColor(0xffffffff.toInt())
        }
        playbackSpeedLabel.text = "播放速度 1.0×"
        val playbackSpeedButton = Button(this).apply {
            stylePreviewButton(this)
            stylePreviewButton(this)
            text = "倍速 1.0×"
            setOnClickListener {
                playbackSpeedStepIndex = (playbackSpeedStepIndex + 1) % playbackSpeedSteps.size
                playbackSpeed = playbackSpeedSteps[playbackSpeedStepIndex]
                playbackSpeedLabel.text = "播放速度 %.1f×".format(Locale.ROOT, playbackSpeed)
                text = "倍速 %.1f×".format(Locale.ROOT, playbackSpeed)
                refreshPlaybackSpeed()
            }
        }
        speedControls.addView(playbackSpeedLabel, LinearLayout.LayoutParams(0, dp(44), 1f))
        speedControls.addView(playbackSpeedButton, LinearLayout.LayoutParams(dp(112), dp(44)))
        page.addView(speedControls, LinearLayout.LayoutParams(-1, dp(46)))

        selector = Spinner(this).apply {
            backgroundTintList = android.content.res.ColorStateList.valueOf(0xffd8c49d.toInt())
        }
        page.addView(selector, LinearLayout.LayoutParams(-1, dp(48)))

        entityControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        entitySelector = Spinner(this)
        previousEntityButton = Button(this).apply {
            stylePreviewButton(this)
            text = "上一实体"
            isEnabled = false
            setOnClickListener { stepEntity(-1) }
        }
        nextEntityButton = Button(this).apply {
            stylePreviewButton(this)
            text = "下一实体"
            isEnabled = false
            setOnClickListener { stepEntity(1) }
        }
        entityControls.addView(entitySelector, LinearLayout.LayoutParams(0, dp(48), 2f).apply { marginEnd = dp(4) })
        entityControls.addView(previousEntityButton, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        entityControls.addView(nextEntityButton, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(4) })
        page.addView(entityControls, LinearLayout.LayoutParams(-1, dp(48)))

        monsterActionControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        monsterActionSelector = Spinner(this)
        playMonsterActionButton = Button(this).apply {
            stylePreviewButton(this)
            text = "播放怪物动作（单次）"
            isEnabled = false
            setOnClickListener { playMonsterActionOnce() }
        }
        monsterActionControls.addView(monsterActionSelector, LinearLayout.LayoutParams(0, dp(48), 0.68f).apply { marginEnd = dp(3) })
        monsterActionControls.addView(playMonsterActionButton, LinearLayout.LayoutParams(0, dp(48), 0.32f).apply { marginStart = dp(3) })
        page.addView(monsterActionControls, LinearLayout.LayoutParams(-1, dp(48)))

        monsterDirectionControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        monsterServerDirectionSelector = Spinner(this).apply {
            adapter = whiteSpinnerAdapter((0..3).map { "方向值 $it" })
        }
        monsterDirectionControls.addView(monsterServerDirectionSelector, LinearLayout.LayoutParams(-1, dp(48)))
        page.addView(monsterDirectionControls, LinearLayout.LayoutParams(-1, dp(48)))

        actionControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        actionModeSelector = Spinner(this)
        directionSelector = Spinner(this)
        actionControls.addView(actionModeSelector, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(6) })
        actionControls.addView(directionSelector, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(6) })
        page.addView(actionControls, LinearLayout.LayoutParams(-1, dp(48)))

        humLevelControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        val humLevelLabel = TextView(this).apply {
            text = "受击角色等级"
            textSize = 14f
            setTextColor(0xffe0d8c8.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        humLevelInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            hint = "输入等级"
            textSize = 14f
            setTextColor(0xffffffff.toInt())
            setHintTextColor(0xff9e9a92.toInt())
        }
        humLevelControls.addView(humLevelLabel, LinearLayout.LayoutParams(0, dp(48), 1f))
        humLevelControls.addView(humLevelInput, LinearLayout.LayoutParams(0, dp(48), 1f))
        page.addView(humLevelControls, LinearLayout.LayoutParams(-1, dp(48)))

        appearanceControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        dressSelector = Spinner(this).apply {
            adapter = whiteSpinnerAdapter(listOf("衣装 2"))
        }
        hairStyleSelector = Spinner(this).apply {
            adapter = whiteSpinnerAdapter(listOf("无头发"))
        }
        sexSelector = Spinner(this).apply {
            adapter = whiteSpinnerAdapter(listOf("男", "女"))
        }
        appearanceControls.addView(dressSelector, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(4) })
        appearanceControls.addView(hairStyleSelector, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        appearanceControls.addView(sexSelector, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(4) })
        page.addView(appearanceControls, LinearLayout.LayoutParams(-1, dp(48)))

        weaponControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        weaponFeatureSelector = Spinner(this).apply {
            adapter = whiteSpinnerAdapter(listOf("无武器"))
        }
        weaponControls.addView(weaponFeatureSelector, LinearLayout.LayoutParams(-1, dp(48)))
        page.addView(weaponControls, LinearLayout.LayoutParams(-1, dp(48)))

        magicEffectControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        magicEffectType0Button = Button(this).apply {
            stylePreviewButton(this)
            text = "地刺 0"
            isEnabled = false
            setOnClickListener { playFixedMagicEffect(0) }
        }
        magicEffectType1Button = Button(this).apply {
            stylePreviewButton(this)
            text = "地刺 1"
            isEnabled = false
            setOnClickListener { playFixedMagicEffect(1) }
        }
        magicEffectType2Button = Button(this).apply {
            stylePreviewButton(this)
            text = "Magic2 A"
            isEnabled = false
            setOnClickListener { playFixedMagicEffect(2) }
        }
        magicEffectType3Button = Button(this).apply {
            stylePreviewButton(this)
            text = "Magic2 B"
            isEnabled = false
            setOnClickListener { playFixedMagicEffect(3) }
        }
        magicEffectControls.addView(magicEffectType0Button, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(2) })
        magicEffectControls.addView(magicEffectType1Button, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(2) })
        magicEffectControls.addView(magicEffectType2Button, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(2) })
        magicEffectControls.addView(magicEffectType3Button, LinearLayout.LayoutParams(0, dp(48), 1f))
        page.addView(magicEffectControls, LinearLayout.LayoutParams(-1, dp(48)))

        frameStatus = TextView(this).apply {
            text = "帧：—"
            textSize = 14f
            setTextColor(0xffffffff.toInt())
            setPadding(dp(0), dp(10), dp(0), dp(10))
        }
        page.addView(frameStatus, LinearLayout.LayoutParams(-1, -2))

        preview = SwappyFrameView(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            contentDescription = "WIL 解码帧预览"
        }
        page.addView(preview, LinearLayout.LayoutParams(-1, 0, 1f))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        previousButton = Button(this).apply {
            stylePreviewButton(this)
            text = "上一帧"
            isEnabled = false
            setOnClickListener { stepFrame(-1) }
        }
        nextButton = Button(this).apply {
            stylePreviewButton(this)
            text = "下一帧"
            isEnabled = false
            setOnClickListener { stepFrame(1) }
        }
        playButton = Button(this).apply {
            stylePreviewButton(this)
            text = "播放"
            isEnabled = false
            setOnClickListener { toggleHumPlayback() }
        }
        val zoomOutButton = Button(this).apply {
            stylePreviewButton(this)
            text = "缩小"
            setOnClickListener { setPreviewScale(previewScale / 1.2f) }
        }
        val zoomInButton = Button(this).apply {
            stylePreviewButton(this)
            text = "放大"
            setOnClickListener { setPreviewScale(previewScale * 1.2f) }
        }
        controls.setPadding(dp(4), dp(2), dp(4), dp(2))
        controls.addView(previousButton, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(3) })
        controls.addView(playButton, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
        controls.addView(nextButton, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
        controls.addView(zoomOutButton, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
        controls.addView(zoomInButton, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(3) })
        // The transport controls are attached once, after the cinema layout is assembled.

        // Cinema layout: the canvas is the upper screen; every control lives below it.
        // Keep the complete control page (including transport buttons) in its own
        // bounded scroll region so it can never overlap or cover the canvas.
        page.removeView(preview)
        title.textSize = 17f
        status.maxLines = 2
        status.setPadding(dp(0), dp(2), dp(0), dp(3))
        frameStatus.maxLines = 2
        frameStatus.setPadding(dp(0), dp(2), dp(0), dp(2))
        page.addView(controls, LinearLayout.LayoutParams(-1, dp(60)))
        page.setPadding(dp(8), dp(4), dp(8), dp(10))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xff171512.toInt())
            clipChildren = true
            clipToPadding = true
        }

        val canvasHost = FrameLayout(this).apply {
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                setColor(0xff393329.toInt())
                setStroke(dp(2), 0xffc5a875.toInt())
                cornerRadius = dp(6).toFloat()
            }
            contentDescription = "独立素材预览画布区域"
        }
        preview.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        canvasHost.addView(preview, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        root.addView(canvasHost, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.33f
        ).apply {
            setMargins(dp(6), dp(6), dp(6), dp(4))
            weight = 0.33f
        })

        val controlHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(3), dp(3), dp(3), dp(3))
            background = GradientDrawable().apply {
                setColor(0xff211e19.toInt())
                setStroke(dp(2), 0xff766447.toInt())
                cornerRadius = dp(6).toFloat()
            }
            contentDescription = "画布下方独立控制区域"
        }
        val controlScroll = ScrollView(this).apply {
            isFillViewport = false
            isVerticalScrollBarEnabled = true
            clipToPadding = true
            addView(page, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ))
        }
        controlHost.addView(controlScroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(controlHost, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 0.67f
        ).apply {
            setMargins(dp(6), dp(4), dp(6), dp(6))
            weight = 0.67f
        })

        // Respect the system navigation inset without allowing controls to overlay the canvas.
        root.setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(0, 0, 0, insets.systemWindowInsetBottom)
            insets
        }
        setContentView(root)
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
        entitySelector.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!suppressEntitySelection && position in monsterEntities.indices) selectEntity(position)
            }
        }
        monsterServerDirectionSelector.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                gameScheduler.setMonsterDirection(position)
            }
        }
        actionModeSelector.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!suppressActionSelection && position in humModes.indices) {
                    humModeIndex = position
                    humFrameIndex = 0
                    updateHumLevelControls()
                    if (humPlaying) {
                        val level = humLevelInput.text.toString().trim().toIntOrNull()
                        val interval = MirActionResolver.resolveFrameTimeMs(humModes[position].action, level)
                        if (interval == null) {
                            stopHumPlayback()
                            frameStatus.text = "原版受击时长由角色等级计算：max(80, 200 - 等级×5)ms；请先输入等级。"
                        } else {
                            humPlaybackFrameTimeMs = scaledFrameTimeMs(interval)
                        }
                    }
                    resetHumClock()
                    if (isHumSelected()) {
                        val action = humModes[position].action
                        when (action) {
                            HumAction.STAND -> gameScheduler.setEntityState(0L, EntityKind.HUM, EntityState.IDLE)
                            HumAction.WALK -> gameScheduler.moveHum(humDirection, running = false)
                            HumAction.RUN -> gameScheduler.moveHum(humDirection, running = true)
                            HumAction.HIT -> gameScheduler.setEntityState(0L, EntityKind.HUM, EntityState.ATTACKING)
                            HumAction.STRUCK -> gameScheduler.setEntityState(0L, EntityKind.HUM, EntityState.STRUCK)
                            HumAction.DIE -> gameScheduler.setEntityState(0L, EntityKind.HUM, EntityState.DYING)
                            else -> gameScheduler.playAction(action)
                        }
                        renderHumFrame(0)
                    }
                }
            }
        }
        dressSelector.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!suppressAppearanceSelection && isHumSelected()) renderHumFrame(humFrameIndex)
            }
        }
        hairStyleSelector.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!suppressAppearanceSelection && isHumSelected()) renderHumFrame(humFrameIndex)
            }
        }
        sexSelector.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!suppressAppearanceSelection) {
                    updateDressFeatureOptions()
                    updateWeaponFeatureOptions()
                    if (isHumSelected()) renderHumFrame(humFrameIndex)
                }
            }
        }
        weaponFeatureSelector.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!suppressWeaponSelection && isHumSelected()) renderHumFrame(humFrameIndex)
            }
        }
        directionSelector.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!suppressActionSelection && position in directionNames.indices) {
                    gameScheduler.setHumDirection(position)
                    humDirection = previewClientState.humDirection
                    humFrameIndex = 0
                    resetHumClock()
                    if (isHumSelected()) renderHumFrame(0)
                }
            }
        }
        setupActionSelectors()
    }

    private fun setupActionSelectors() {
        val modeAdapter = whiteSpinnerAdapter(humModes.map { it.label })
        val directionAdapter = whiteSpinnerAdapter(directionNames)
        actionModeSelector.adapter = modeAdapter
        directionSelector.adapter = directionAdapter
        actionModeSelector.setSelection(0)
        directionSelector.setSelection(0)
    }

    private fun whiteSpinnerAdapter(items: List<String>): ArrayAdapter<String> =
        object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
                return (super.getView(position, convertView, parent) as TextView).apply {
                    setTextColor(0xffffffff.toInt())
                    textSize = 14f
                }
            }
            override fun getDropDownView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
                return (super.getDropDownView(position, convertView, parent) as TextView).apply {
                    setTextColor(0xffffffff.toInt())
                    setBackgroundColor(0xff29251e.toInt())
                    textSize = 14f
                    setPadding(18, 14, 18, 14)
                }
            }
        }

    private fun scanLibraries() {
        val data = dataDirectory
        if (!data.isDirectory) {
            status.text = "未找到素材目录：${data.absolutePath}"
            libraries = emptyList()
            updateLibrarySelector()
            inspectOptionalDbFiles()
            return
        }
        val pairScan = WilWixLibraryScanner.scan(data)
        libraries = pairScan.pairs.map { LibraryPair(it.name, it.wil, it.wix) }
        val skippedSummary = pairScan.skippedBases.take(8).joinToString(", ")
        val skippedText = if (pairScan.skippedBases.isEmpty()) "" else
            "；不完整/歧义配对已跳过 ${pairScan.skippedBases.size} 组：${skippedSummary}"

        status.text = "Data 素材库配对：${libraries.size} 组${skippedText}；Server/版本目录中的 Monster.DB、Magic.DB 按可选文件扫描"
        inspectHairLibrary()
        inspectWeaponLibrary()
        updateLibrarySelector()
        inspectOptionalDbFiles()
    }

    private fun inspectHairLibrary() {
        val pair = libraries.firstOrNull { it.name.equals("Hair", true) }
        val sequence = ++hairInspectSequence
        if (pair == null) {
            hairStyleCount = 0
            updateAppearanceControls()
            return
        }
        Thread({
            val count = try {
                WilLibrary(pair.wil, pair.wix).use { it.indexEntryCount }
            } catch (_: Exception) {
                0
            }
            runOnUiThread {
                if (sequence != hairInspectSequence) return@runOnUiThread
                hairStyleCount = count / (HumLayerResolver.FRAMES_PER_DIRECTION_SET * 2)
                suppressAppearanceSelection = true
                hairStyleSelector.adapter = whiteSpinnerAdapter(
                    (0 until hairStyleCount).map { if (it == 0) "无头发" else "发型 $it" }.ifEmpty { listOf("无头发") }
                )
                hairStyleSelector.setSelection(if (hairStyleCount > 1) 1 else 0)
                suppressAppearanceSelection = false
                updateAppearanceControls()
                if (isHumSelected()) renderHumFrame(humFrameIndex)
            }
        }, "hair-index-inspection").start()
    }

    private fun inspectHumBodyLibraries(basePair: LibraryPair) {
        val sequence = ++humBodyInspectSequence
        val pairs = linkedMapOf<Int, LibraryPair>(0 to basePair)
        val root = dataDirectory.parentFile ?: dataDirectory
        for (fileIndex in 50..127) {
            val pair = AssetPathResolver.resolveWilWix(root, "Graphics/Human/$fileIndex.wil") ?: continue
            pairs[fileIndex] = LibraryPair(fileIndex.toString(), pair.first, pair.second)
        }
        Thread({
            val completeGroups = pairs.mapNotNull { (slot, libraryPair) ->
                val groups = try {
                    WilLibrary(libraryPair.wil, libraryPair.wix).use { library ->
                        CompleteFrameGroupValidator.completeGroups(
                            library.indexEntryCount,
                            HumLayerResolver.FRAMES_PER_DIRECTION_SET,
                            library::hasValidFrame
                        )
                    }
                } catch (_: Exception) {
                    emptySet()
                }
                if (groups.isNotEmpty()) slot to groups else null
            }.toMap()
            runOnUiThread {
                if (sequence != humBodyInspectSequence) return@runOnUiThread
                humBodyLibraryPairs = pairs.filterKeys { it in completeGroups.keys }
                humBodyCompleteFrameGroups = completeGroups
                updateDressFeatureOptions()
                updateAppearanceControls()
                if (isHumSelected()) renderHumFrame(humFrameIndex)
            }
        }, "hum-body-index-inspection").start()
    }

    private fun updateDressFeatureOptions() {
        val sex = sexSelector.selectedItemPosition.coerceIn(0, 1)
        val features = (0..255).filter { feature ->
            val request = HumBodyAssetResolver.resolve(feature, sex, 0) ?: return@filter false
            val completeGroups = humBodyCompleteFrameGroups[request.librarySlot] ?: return@filter false
            request.imageIndex / HumLayerResolver.FRAMES_PER_DIRECTION_SET in completeGroups
        }
        val selectedFeature = dressFeatureOptions.getOrNull(dressSelector.selectedItemPosition)
        dressFeatureOptions = features
        suppressAppearanceSelection = true
        dressSelector.adapter = whiteSpinnerAdapter(
            features.map { "衣装 $it" }.ifEmpty { listOf("衣装未核验") }
        )
        val selectedIndex = selectedFeature?.let { features.indexOf(it) }?.takeIf { it >= 0 }
            ?: features.indexOf(2).takeIf { it >= 0 }
            ?: 0
        dressSelector.setSelection(selectedIndex)
        suppressAppearanceSelection = false
    }

    private fun updateAppearanceControls() {
        appearanceControls.visibility =
            if (isHumSelected() && dressFeatureOptions.isNotEmpty()) View.VISIBLE else View.GONE
        updateWeaponControls()
    }

    private fun inspectWeaponLibrary() {
        // Original ClMain.GetWWeaponImg uses Data/Weapon.wil for FileIdx < 100.
        // FileIdx >= 100 uses the exact sibling path Graphics/Weapon/FileIdx.wil.
        val pairs = linkedMapOf<Int, LibraryPair>()
        libraries.firstOrNull { it.name.equals("Weapon", true) }?.let { pairs[0] = it }
        val root = dataDirectory.parentFile ?: dataDirectory
        for (fileIndex in 100..127) {
            val pair = AssetPathResolver.resolveWilWix(root, "Graphics/Weapon/$fileIndex.wil") ?: continue
            pairs[fileIndex] = LibraryPair(fileIndex.toString(), pair.first, pair.second)
        }
        val sequence = ++weaponInspectSequence
        Thread({
            val completeGroups = pairs.mapNotNull { (slot, pair) ->
                val groups = try {
                    WilLibrary(pair.wil, pair.wix).use { library ->
                        CompleteFrameGroupValidator.completeGroups(
                            library.indexEntryCount,
                            HumLayerResolver.FRAMES_PER_DIRECTION_SET,
                            library::hasValidFrame
                        )
                    }
                } catch (_: Exception) {
                    emptySet()
                }
                if (groups.isNotEmpty()) slot to groups else null
            }.toMap()
            runOnUiThread {
                if (sequence != weaponInspectSequence) return@runOnUiThread
                weaponLibraryPairs = pairs.filterKeys { it in completeGroups.keys }
                weaponCompleteFrameGroups = completeGroups
                updateWeaponFeatureOptions()
                updateWeaponControls()
                if (isHumSelected()) renderHumFrame(humFrameIndex)
            }
        }, "weapon-index-inspection").start()
    }

    private fun updateWeaponFeatureOptions() {
        val sex = sexSelector.selectedItemPosition.coerceIn(0, 1)
        val features = (0..255).filter { feature ->
            val request = WeaponAssetResolver.resolve(feature, sex, 0) ?: return@filter false
            val completeGroups = weaponCompleteFrameGroups[request.librarySlot] ?: return@filter false
            request.imageIndex / HumLayerResolver.FRAMES_PER_DIRECTION_SET in completeGroups
        }
        weaponFeatureOptions = features
        val selectedFeature = weaponFeatureSelector.selectedItemPosition
            .takeIf { it > 0 }?.let { weaponFeatureOptions.getOrNull(it - 1) }
        suppressWeaponSelection = true
        weaponFeatureSelector.adapter = whiteSpinnerAdapter(
            listOf("无武器") + weaponFeatureOptions.map { "武器特征 $it" }
        )
        weaponFeatureSelector.setSelection(selectedFeature?.let { weaponFeatureOptions.indexOf(it) + 1 }?.takeIf { it > 0 } ?: 0)
        suppressWeaponSelection = false
    }

    private fun updateWeaponControls() {
        weaponControls.visibility =
            if (isHumSelected() && dressFeatureOptions.isNotEmpty() && weaponFeatureOptions.isNotEmpty()) View.VISIBLE else View.GONE
    }

    private fun inspectOptionalDbFiles() {
        monsterEntities = emptyList()
        selectedEntityIndex = -1
        entityControls.visibility = View.GONE
        val sequence = ++dbInspectSequence
        Thread({
            val root = dataDirectory.parentFile ?: dataDirectory
            val candidates = OptionalDbDiscovery.discover(root)
            val primaryMonster = OptionalDbDiscovery.selectMonsterTable(root, candidates)
            var loadedEntities: List<EntityItem> = emptyList()
            val summaries = candidates.map { dbFile ->
                val relativePath = try {
                    dbFile.relativeTo(root).invariantSeparatorsPath
                } catch (_: Exception) {
                    dbFile.absolutePath
                }
                val result = try {
                    val format = DbfNative.inspect(dbFile.absolutePath)
                    if (format.startsWith("Paradox .DB table detected")) {
                        if (dbFile.name.equals("Monster.DB", true) && dbFile == primaryMonster) {
                            val table = ParadoxDbReader.read(dbFile)
                            loadedEntities = table.rows.mapIndexed { index, row ->
                                EntityItem.fromParadoxRow(index, row)
                            }
                            "Paradox v${table.fileVersion}; rows=${table.rows.size}/${table.declaredRecordCount}; fields=${table.fieldNames.joinToString(", ")}; selected for entity preview"
                        } else if (dbFile.name.equals("Monster.DB", true)) {
                            if (primaryMonster != null) {
                                "Paradox Monster.DB candidate; not selected because another source candidate has precedence"
                            } else {
                                "Paradox Monster.DB candidate; not auto-selected because multiple server versions are ambiguous"
                            }
                        } else {
                            val table = ParadoxDbReader.read(dbFile)
                            "Paradox v${table.fileVersion}; rows=${table.rows.size}/${table.declaredRecordCount}; fields=${table.fieldNames.joinToString(", ")}"
                        }
                    } else if (format.startsWith("dBASE rows=")) {
                        if (dbFile.name.equals("Monster.DB", true) && dbFile == primaryMonster) {
                            val table = DbfTableCodec.parse(DbfNative.readTable(dbFile.absolutePath))
                            loadedEntities = table.rows.mapIndexed { index, row ->
                                EntityItem.fromDbfRow(index, row)
                            }
                            "dBASE rows=${table.rows.size}; fields=${table.columns.joinToString(", ") { it.name }}; codepage=0x${table.languageDriver.toString(16)}; selected for entity preview"
                        } else if (dbFile.name.equals("Monster.DB", true)) {
                            if (primaryMonster != null) {
                                "dBASE Monster.DB candidate; not selected because another source candidate has precedence"
                            } else {
                                "dBASE Monster.DB candidate; not auto-selected because multiple server versions are ambiguous"
                            }
                        } else {
                            format
                        }
                    } else {
                        format
                    }
                } catch (error: Exception) {
                    "inspection failed: ${error.message}"
                }
                "$relativePath: $result"
            }
            runOnUiThread {
                if (sequence == dbInspectSequence) {
                    if (loadedEntities.isNotEmpty()) {
                        monsterEntities = loadedEntities
                        updateEntitySelector()
                    }
                    val dbSummary = if (candidates.isEmpty()) {
                        "可选 DB：未发现（正常跳过）"
                    } else {
                        "可选 DB：${candidates.size} 个文件；${summaries.joinToString(" | ")}"
                    }
                    status.text = (status.text.toString() + "\n" + dbSummary).take(900)
                }
            }
        }, "optional-db-inspection").start()
    }

    private fun updateEntitySelector() {
        if (monsterEntities.isEmpty()) {
            entityControls.visibility = View.GONE
            selectedEntityIndex = -1
            previousEntityButton.isEnabled = false
            nextEntityButton.isEnabled = false
            return
        }
        entityControls.visibility = View.VISIBLE
        entitySelector.adapter = whiteSpinnerAdapter(monsterEntities.mapIndexed { index, item ->
            "${index + 1}. ${item.name ?: "未命名实体"}"
        })
        suppressEntitySelection = true
        entitySelector.setSelection(0)
        suppressEntitySelection = false
        selectEntity(0)
    }

    private fun selectEntity(index: Int) {
        if (index !in monsterEntities.indices) return
        stopHumPlayback()
        stopMagicPlayback()
        stopMonsterPlayback()
        selectedEntityIndex = index
        val item = monsterEntities[index]
        val uid = item.recordIndex.toLong() + 1L
        item.appearance?.let { gameScheduler.spawnEntity(uid, it) }
        gameScheduler.selectEntity(uid)
        previousEntityButton.isEnabled = index > 0
        nextEntityButton.isEnabled = index < monsterEntities.lastIndex
        val actionSet = if (item.race != null && item.appearance != null) {
            MonsterActionResolver.resolve(item.race, item.appearance)
        } else null
        val actionSummary = actionSet?.let { resolved ->
            "第二优先级原版 MA${resolved.tableId}：${resolved.actions.filterValues { it.frame > 0 }.keys.joinToString("/") { it.name }}"
        } ?: "原版 Race 无匹配动作表"
        val assetRequest = item.appearance?.let { MonsterAssetResolver.resolve(it) }
        val assetSummary = assetRequest?.let { asset ->
            val assetState = if (resolveMonsterLibraryPair(asset) != null) "已找到" else "缺失"
            "${asset.relativeWilPath} ($assetState) + offset=${asset.frameOffset}"
        } ?: "Appr 缺失/无效"
        status.text = "SELECT_ENTITY(row=${previewClientState.selectedEntityRowIndex}) → 客户端；实体 ${index + 1}/${monsterEntities.size}: ${item.name ?: "未命名"} | Race=${item.race ?: "—"} | RaceImg=${item.raceImg ?: "—"} | Appr=${item.appearance ?: "—"} | Lvl=${item.level ?: "—"}；$actionSummary；原版素材映射按 Appr（RaceImg仅保留原值）：$assetSummary；本地模拟服务端 dir 0..3 原值直通方向槽，不猜测方位顺序"
        updateMonsterActionControls(item)
    }

    private fun stepEntity(delta: Int) {
        if (monsterEntities.isEmpty()) return
        val target = (selectedEntityIndex + delta).coerceIn(0, monsterEntities.lastIndex)
        suppressEntitySelection = true
        entitySelector.setSelection(target)
        suppressEntitySelection = false
        selectEntity(target)
    }

    private fun updateLibrarySelector() {
        val names = libraries.map { pair -> "${pair.name}   (${pair.wil.length() / 1024} KiB)" }
        selector.adapter = whiteSpinnerAdapter(names)
        if (libraries.isNotEmpty()) {
            suppressSelection = true
            selector.setSelection(0)
            suppressSelection = false
            selectedLibrary = 0
            inspectSelectedLibrary()
        } else {
            selectedLibrary = -1
            stopHumPlayback()
            selectedFrameCount = 0
            actionControls.visibility = View.GONE
            frameStatus.text = "没有找到成对的 .wil / .wix 文件"
            preview.clearFrames()
            releaseCurrentBitmaps()
            updateFrameButtons()
        }
    }

    private fun inspectSelectedLibrary() {
        stopHumPlayback()
        stopMagicPlayback()
        stopMonsterPlayback()
        currentLoadSequence++
        releaseCurrentBitmaps()
        val pair = libraries.getOrNull(selectedLibrary) ?: return
        val isHum = pair.name.equals("Hum", true)
        humBodyInspectSequence++
        dressFeatureOptions = emptyList()
        humBodyLibraryPairs = emptyMap()
        humBodyCompleteFrameGroups = emptyMap()
        actionControls.visibility = if (isHum) View.VISIBLE else View.GONE
        updateAppearanceControls()
        updateMagicEffectControls()
        playButton.isEnabled = isHum
        if (isHum) {
            humModeIndex = 0
            humDirection = 0
            humFrameIndex = 0
            gameScheduler.playAction(humModes[0].action)
            suppressActionSelection = true
            actionModeSelector.setSelection(0)
            directionSelector.setSelection(0)
            suppressActionSelection = false
        }
        val sequence = currentLoadSequence
        status.text = "正在读取 ${pair.name} 的 WIX 索引…"
        Thread({
            try {
                WilLibrary(pair.wil, pair.wix).use { library ->
                    val count = library.indexEntryCount
                    runOnUiThread {
                        if (sequence != currentLoadSequence) return@runOnUiThread
                        selectedFrameCount = count
                        if (isHum) {
                            inspectHumBodyLibraries(pair)
                            updateAppearanceControls()
                            status.text = "Hum：待机/行走/跑步使用十周年移植端参数；扩展动作使用原版 HA 表；衣装动态库按原版 Graphics/Human 路径核验；方向 0..7"
                        } else {
                            status.text = "${pair.name}：索引项 ${count}，空槽位会跳过"
                            showFrame(0)
                        }
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    if (sequence != currentLoadSequence) return@runOnUiThread
                    selectedFrameCount = 0
                    frameStatus.text = "索引读取失败：${error.message}"
                    status.text = "${pair.name} 无法读取；请确认是完整原版 WIL/WIX，不是 Git LFS 指针文件。"
                    updateFrameButtons()
                }
            }
        }, "wil-index-read").start()
    }

    private fun isHumSelected(): Boolean = libraries.getOrNull(selectedLibrary)?.name.equals("Hum", true)

    private fun currentHumFrameIndex(frameInAction: Int): Int {
        val mode = humModes[humModeIndex]
        return MirActionResolver.humFrameIndex(mode.action, humDirection, frameInAction)
            ?: error("Hum action frame out of range: action=${mode.action}, dir=$humDirection, frame=$frameInAction")
    }

    private fun setPreviewScale(value: Float) {
        previewScale = value.coerceIn(0.2f, 5.0f)
        if (::preview.isInitialized) preview.setUserScale(previewScale)
    }

    private fun scaledFrameTimeMs(baseFrameTimeMs: Long): Long =
        if (baseFrameTimeMs <= 0L) baseFrameTimeMs
        else maxOf(1L, (baseFrameTimeMs / playbackSpeed).toLong())

    /** Playback speed changes presentation timing only; original action constants stay unchanged. */
    private fun refreshPlaybackSpeed() {
        if (humPlaying) {
            val mode = humModes.getOrNull(humModeIndex)
            val level = humLevelInput.text.toString().trim().toIntOrNull()
            val base = mode?.let { MirActionResolver.resolveFrameTimeMs(it.action, level) }
            if (base == null) {
                stopHumPlayback()
            } else {
                humPlaybackFrameTimeMs = scaledFrameTimeMs(base)
                resetHumClock()
            }
        }
        if (monsterPlaying && monsterBaseFrameTimeMs > 0L) {
            monsterFrameTimeMs = scaledFrameTimeMs(monsterBaseFrameTimeMs)
            monsterStartedAt = SystemClock.uptimeMillis()
        }
        activeMonsterDeathEffect?.resetClock(SystemClock.uptimeMillis())
    }

    private fun resetHumClock() {
        humFrameStartedAt = SystemClock.uptimeMillis()
        if (humPlaying) {
            Choreographer.getInstance().removeFrameCallback(animationCallback)
            Choreographer.getInstance().postFrameCallback(animationCallback)
        }
    }

    private fun updateHumLevelControls() {
        if (!::humLevelControls.isInitialized) return
        val needsLevel = humModes.getOrNull(humModeIndex)?.spec?.requiresCharacterLevel == true
        humLevelControls.visibility = if (isHumSelected() && needsLevel) View.VISIBLE else View.GONE
    }

    private fun toggleHumPlayback() {
        if (!isHumSelected()) return
        if (humPlaying) {
            stopHumPlayback()
        } else {
            val mode = humModes.getOrNull(humModeIndex) ?: return
            // Invalidate any manual/stale decode before playback takes ownership
            // of the Hum request slot. All playback frames must pass through the
            // same in-flight/coalescing state machine.
            currentLoadSequence++
            humDecodeRequestId++
            humDecodeInFlight = false
            pendingHumFrame = null
            // A completed one-shot action restarts from its first frame on replay.
            if (!mode.spec.loops && humFrameIndex >= mode.frameCount - 1) {
                humFrameIndex = 0
            }
            val requestedAction = mode.action
            val level = humLevelInput.text.toString().trim().toIntOrNull()
            val frameTime = MirActionResolver.resolveFrameTimeMs(requestedAction, level)
            if (frameTime == null) {
                frameStatus.text = "原版受击时长由角色等级计算：max(80, 200 - 等级×5)ms；请先输入非负等级。"
                return
            }
            humPlaybackFrameTimeMs = scaledFrameTimeMs(frameTime)
            gameScheduler.playAction(requestedAction)
            val clientAction = previewClientState.selectedAction ?: return
            val clientModeIndex = humModes.indexOfFirst { it.action == clientAction }
            if (clientModeIndex >= 0) humModeIndex = clientModeIndex
            stopMagicPlayback()
            stopMonsterPlayback()
            humPlaying = true
            humFrameStartedAt = SystemClock.uptimeMillis()
            playButton.text = "暂停"
            renderHumFrame(humFrameIndex)
            Choreographer.getInstance().postFrameCallback(animationCallback)
        }
    }

    private fun stopHumPlayback() {
        currentLoadSequence++
        humPlaying = false
        pendingHumFrame = null
        // Invalidate any in-flight decode before a manual frame selection or a
        // subsequent playback can replace its request id. Otherwise the stale
        // completion is ignored and can leave humDecodeInFlight latched forever.
        humDecodeRequestId++
        humDecodeInFlight = false
        if (!magicPlaying && !monsterPlaying && !monsterEffectPlaying) Choreographer.getInstance().removeFrameCallback(animationCallback)
        if (::playButton.isInitialized) playButton.text = "播放"
    }

    private fun stopMagicPlayback() {
        currentLoadSequence++
        previewClientState.clearMagicEffects()
        magicPlaying = false
        lastMagicFrameIndex = -1
        if (!humPlaying && !monsterPlaying && !monsterEffectPlaying) Choreographer.getInstance().removeFrameCallback(animationCallback)
    }

    private fun stopMonsterPlayback() {
        currentLoadSequence++
        monsterPlaying = false
        monsterEffectPlaying = false
        activeMonsterDeathEffect = null
        activeMonsterDeathEffectPair = null
        lastMonsterEffectFrameIndex = -1
        lastMonsterFrameIndex = -1
        if (!humPlaying && !magicPlaying) Choreographer.getInstance().removeFrameCallback(animationCallback)
    }

    private fun magicLibraryName(library: MagicLibrary): String =
        MagicLibraryAssetResolver.dataLibraryName(library)

    private fun magicLibraryPair(library: MagicLibrary): LibraryPair? {
        val name = magicLibraryName(library)
        return libraries.firstOrNull { it.name.equals(name, true) }
    }

    private fun updateMagicEffectControls() {
        val hasMonster14 = magicLibraryPair(MagicLibrary.MONSTER14) != null
        val hasMagic2 = magicLibraryPair(MagicLibrary.MAGIC2) != null
        magicEffectControls.visibility = if (hasMonster14 || hasMagic2) View.VISIBLE else View.GONE
        magicEffectType0Button.text = if (hasMonster14) "地刺 0" else "地刺 0（库路径待核验）"
        magicEffectType1Button.text = if (hasMonster14) "地刺 1" else "地刺 1（库路径待核验）"
        magicEffectType0Button.isEnabled = hasMonster14
        magicEffectType1Button.isEnabled = hasMonster14
        magicEffectType2Button.isEnabled = hasMagic2
        magicEffectType3Button.isEnabled = hasMagic2
    }

    private fun playFixedMagicEffect(effectType: Int) {
        val spec = FixedMagicEffectResolver.resolveClMainType(effectType) ?: return
        val pair = magicLibraryPair(spec.library)
        if (pair == null) {
            val libraryName = magicLibraryName(spec.library)
            frameStatus.text = "缺少原版特效库：$libraryName.wil/.wix"
            return
        }
        val frameCount = try {
            WilLibrary(pair.wil, pair.wix).use { it.indexEntryCount }
        } catch (error: Exception) {
            frameStatus.text = "特效库索引读取失败：${error.message}"
            return
        }
        if (spec.frameStart + spec.frameCount > frameCount) {
            frameStatus.text = "${pair.name} 特效帧范围超出索引：${spec.frameStart}+${spec.frameCount} / $frameCount"
            return
        }
        stopHumPlayback()
        stopMonsterPlayback()
        stopMagicPlayback()
        magicPlaying = true
        lastMagicFrameIndex = -1
        gameScheduler.spawnFixedMagicEffect(effectType, mapX = 0, mapY = 0)
        frameStatus.text = "${pair.name} 固定位置特效 · 起始帧 ${spec.frameStart} · ${spec.frameCount}帧 · ${spec.frameTimeMs}ms"
        Choreographer.getInstance().postFrameCallback(animationCallback)
    }

    private fun resolveMonsterLibraryPair(asset: MonsterAssetRequest): LibraryPair? {
        // Follow the exact original GetMonImg relative path first; a same-named
        // Data library must never override a Graphics/Monster dynamic component.
        val root = dataDirectory.parentFile ?: return null
        val pair = AssetPathResolver.resolveWilWix(root, asset.relativeWilPath) ?: return null
        return LibraryPair(asset.libraryName, pair.first, pair.second)
    }

    private fun updateMonsterActionControls(item: EntityItem) {
        val actionSet = if (item.race != null && item.appearance != null) {
            MonsterActionResolver.resolve(item.race, item.appearance)
        } else null
        val asset = item.appearance?.let { MonsterAssetResolver.resolve(it) }
        selectedMonsterLibraryPair = asset?.let { resolveMonsterLibraryPair(it) }
        monsterActionChoices = actionSet?.let { MonsterActionResolver.playableActions(it) } ?: emptyList()
        monsterActionSelector.adapter = whiteSpinnerAdapter(monsterActionChoices.map { it.label })
        val isNpcRace = item.race == 50
        monsterActionControls.visibility =
            if (!isNpcRace && selectedMonsterLibraryPair != null && monsterActionChoices.isNotEmpty()) View.VISIBLE else View.GONE
        monsterDirectionControls.visibility = monsterActionControls.visibility
        if (isNpcRace) {
            frameStatus.text = "Race=50 属于 TNpcActor 路径，使用 GetNpcOffset 与 NPC 专用动作/特效；不按怪物 GetOffset 播放"
        }
        monsterLibraryFrameCount = 0
        playMonsterActionButton.isEnabled = false
        val pair = selectedMonsterLibraryPair
        val sequence = ++monsterAssetInspectSequence
        if (pair != null && monsterActionChoices.isNotEmpty()) {
            Thread({
                val count = try {
                    WilLibrary(pair.wil, pair.wix).use { it.indexEntryCount }
                } catch (_: Exception) {
                    0
                }
                runOnUiThread {
                    if (sequence != monsterAssetInspectSequence || selectedMonsterLibraryPair != pair) return@runOnUiThread
                    monsterLibraryFrameCount = count
                    playMonsterActionButton.isEnabled = count > 0
                    frameStatus.text = "怪物素材库 ${pair.name}：$count 帧；动作索引已就绪"
                }
            }, "monster-library-index").start()
        }
    }

    private fun playMonsterActionOnce() {
        val item = monsterEntities.getOrNull(selectedEntityIndex) ?: return
        val race = item.race ?: return
        val appearance = item.appearance ?: return
        val selectedAction = monsterActionChoices.getOrNull(monsterActionSelector.selectedItemPosition) ?: return
        // Simulated server sends only the semantic action; the client owns MA frame resolution.
        val uid = item.recordIndex.toLong() + 1L
        when (selectedAction) {
            MonsterAction.STAND -> gameScheduler.setEntityState(uid, EntityKind.MONSTER, EntityState.IDLE)
            MonsterAction.WALK -> gameScheduler.moveMonster(uid, previewClientState.monsterDirection)
            MonsterAction.ATTACK -> gameScheduler.setEntityState(uid, EntityKind.MONSTER, EntityState.ATTACKING)
            MonsterAction.STRUCK -> gameScheduler.setEntityState(uid, EntityKind.MONSTER, EntityState.STRUCK)
            MonsterAction.DIE -> gameScheduler.setEntityState(uid, EntityKind.MONSTER, EntityState.DYING)
            MonsterAction.DIE_FINAL -> gameScheduler.setEntityState(uid, EntityKind.MONSTER, EntityState.DEAD)
            MonsterAction.DEATH -> gameScheduler.setEntityState(uid, EntityKind.MONSTER, EntityState.SKELETON)
            MonsterAction.CRITICAL -> gameScheduler.playMonsterAction(selectedAction)
        }
        val action = previewClientState.selectedMonsterAction ?: return
        // Original TActor copies msg.dir to m_btDir and uses it directly in the frame stride.
        // The original client consumes msg.dir unchanged. This local simulator supplies only its user-locked 0..3 range.
        val spec = MonsterPreviewResolver.resolve(race, appearance, action, previewClientState.monsterDirection) ?: return
        val pair = selectedMonsterLibraryPair ?: return
        if (spec.frameStart < 0 || spec.frameStart + spec.frameCount > monsterLibraryFrameCount) {
            frameStatus.text = "怪物动作帧范围无效：${spec.frameStart}+${spec.frameCount} / ${monsterLibraryFrameCount}"
            return
        }
        val frameValidationError = try {
            WilLibrary(pair.wil, pair.wix).use { library ->
                for (frameIndex in spec.frameStart until (spec.frameStart + spec.frameCount)) {
                    require(library.hasImage(frameIndex)) { "WIX 空帧槽位：$frameIndex" }
                    library.frameInfo(frameIndex)
                }
            }
            null
        } catch (error: Exception) {
            error.message ?: error.javaClass.simpleName
        }
        if (frameValidationError != null) {
            frameStatus.text = "怪物动作帧预检失败：$frameValidationError"
            return
        }

        // Original PlayScn.NewActor maps Race 36/37 to TExplosionSpider/TFlyingSpider.
        // Their actor-owned death overlays are independent of the body's ActDie frames.
        val dieAction = if (action == MonsterAction.DIE) {
            MonsterActionResolver.resolve(race, appearance)?.actions?.get(MonsterAction.DIE)
        } else null
        val deathEffect = MonsterDeathEffectResolver.resolve(race, dieAction)
        var deathEffectPair: LibraryPair? = null
        var deathEffectIssue: String? = null
        if (deathEffect != null && deathEffect.effect.alphaBlend) {
            // Original boC8=true calls DrawBlend(..., 1); its blend equation is not yet
            // verified, so do not silently substitute ordinary GL source-alpha blending.
            deathEffectIssue = "原版 DrawBlend(...,1) 混合模式尚未核验，暂不绘制该叠加特效"
        } else if (deathEffect != null) {
            val candidate = magicLibraryPair(deathEffect.effect.library)
            if (candidate == null) {
                deathEffectIssue = "死亡叠加特效库缺失：${MagicLibraryAssetResolver.dataLibraryName(deathEffect.effect.library)}.wil/.wix"
            } else {
                val effectValidationError = try {
                    WilLibrary(candidate.wil, candidate.wix).use { library ->
                        val end = deathEffect.effect.frameStart + deathEffect.effect.frameCount
                        require(deathEffect.effect.frameStart >= 0 && end <= library.indexEntryCount) {
                            "特效帧范围越界：${deathEffect.effect.frameStart}+${deathEffect.effect.frameCount}/${library.indexEntryCount}"
                        }
                        for (frameIndex in deathEffect.effect.frameStart until end) {
                            require(library.hasImage(frameIndex)) { "特效 WIX 空帧槽位：$frameIndex" }
                            library.frameInfo(frameIndex)
                        }
                    }
                    null
                } catch (error: Exception) {
                    error.message ?: error.javaClass.simpleName
                }
                if (effectValidationError == null) deathEffectPair = candidate
                else deathEffectIssue = "死亡叠加特效预检失败：$effectValidationError"
            }
        }

        stopHumPlayback()
        stopMagicPlayback()
        stopMonsterPlayback()
        selectedMonsterLibraryPair = pair
        monsterFrameStart = spec.frameStart
        monsterFrameCount = spec.frameCount
        monsterBaseFrameTimeMs = spec.frameTimeMs
        monsterFrameTimeMs = scaledFrameTimeMs(spec.frameTimeMs)
        monsterStartedAt = SystemClock.uptimeMillis()
        lastMonsterFrameIndex = -1
        lastMonsterEffectFrameIndex = -1
        activeMonsterDeathEffect = if (deathEffectPair != null && deathEffect != null) {
            MagicEntity(deathEffect.effect, mapX = 0, mapY = 0, startTimeMs = monsterStartedAt)
        } else null
        activeMonsterDeathEffectPair = deathEffectPair
        monsterEffectPlaying = activeMonsterDeathEffect != null
        monsterPlaying = true
        val effectStatus = when {
            deathEffect == null -> ""
            deathEffectPair != null -> " · 原版死亡叠加特效 ${deathEffect.effect.library}#${deathEffect.effect.frameStart}+${deathEffect.effect.frameCount}"
            deathEffectIssue != null -> " · $deathEffectIssue"
            else -> ""
        }
        frameStatus.text = "怪物单次动作：原版MA表/原版WIL组件映射 · ${spec.libraryName} · ${spec.action.label} · 服务端 dir ${previewClientState.monsterDirection}（原版客户端直接作为方向槽 ${spec.directionSlot}） · WIL帧 ${spec.frameStart} 起 · ${spec.frameCount}帧/${spec.frameTimeMs}ms · 速度${"%.2f".format(Locale.ROOT, playbackSpeed)}×$effectStatus"
        Choreographer.getInstance().postFrameCallback(animationCallback)
    }

    private fun renderMonsterFrame(index: Int, effectFrameIndex: Int? = null) {
        val pair = selectedMonsterLibraryPair ?: return
        val effectPair = if (effectFrameIndex != null) activeMonsterDeathEffectPair else null
        val effectSpec = activeMonsterDeathEffect?.spec
        val effectOffsetX = effectSpec?.drawOffsetX ?: 0
        val effectOffsetY = effectSpec?.drawOffsetY ?: 0
        val sequence = ++currentLoadSequence
        Log.d("Mir2FrameDiag", "MON_REQUEST seq=$sequence index=$index effect=${effectFrameIndex ?: -1} library=${pair.name} path=${pair.wil.absolutePath}")
        frameDecodeExecutor.execute {
            if (sequence != currentLoadSequence) {
                Log.d("Mir2FrameDiag", "MON_DROP_BEFORE_DECODE seq=$sequence current=$currentLoadSequence index=$index")
                return@execute
            }
            var decodedBody: Pair<Bitmap, WilLibrary.FrameInfo>? = null
            var decodedOverlay: Pair<Bitmap, WilLibrary.FrameInfo>? = null
            var overlayIssue: String? = null
            try {
                val decodeStartedAt = SystemClock.elapsedRealtime()
                decodedBody = decodeCachedFrame(pair, index, WilLibrary.DEFAULT_MAX_FRAME_BYTES)
                Log.d("Mir2FrameDiag", "MON_DECODE seq=$sequence index=$index elapsedMs=${SystemClock.elapsedRealtime() - decodeStartedAt} bitmap=${decodedBody.first.width}x${decodedBody.first.height} bytes=${decodedBody.first.allocationByteCount} recycled=${decodedBody.first.isRecycled} info=${decodedBody.second.width}x${decodedBody.second.height} hotDraw=${decodedBody.second.drawX},${decodedBody.second.drawY}")
                if (sequence != currentLoadSequence) {
                    Log.d("Mir2FrameDiag", "MON_DROP_AFTER_DECODE seq=$sequence current=$currentLoadSequence index=$index")
                    decodedBody.first.recycle()
                    return@execute
                }
                if (effectFrameIndex != null && effectPair != null) {
                    try {
                        decodedOverlay = decodeCachedFrame(effectPair, effectFrameIndex, WilLibrary.DEFAULT_MAX_FRAME_BYTES)
                    } catch (error: Exception) {
                        overlayIssue = error.message ?: error.javaClass.simpleName
                    }
                }
                if (sequence != currentLoadSequence) {
                    decodedBody.first.recycle()
                    decodedOverlay?.first?.recycle()
                    return@execute
                }
                val body = requireNotNull(decodedBody)
                val overlay = decodedOverlay
                runOnUiThread {
                    if (sequence != currentLoadSequence ||
                        lastMonsterFrameIndex != index ||
                        (effectFrameIndex ?: -1) != lastMonsterEffectFrameIndex
                    ) {
                        body.first.recycle()
                        overlay?.first?.recycle()
                        return@runOnUiThread
                    }
                    Log.d("Mir2FrameDiag", "MON_HANDOFF seq=$sequence index=$index effect=${effectFrameIndex ?: -1} bitmap=${body.first.width}x${body.first.height}")
                    replacePreviewBitmaps(
                        body,
                        null,
                        overlay = overlay,
                        overlayOffsetX = effectOffsetX,
                        overlayOffsetY = effectOffsetY
                    )
                    if (effectFrameIndex != null && overlay == null) {
                        monsterEffectPlaying = false
                        activeMonsterDeathEffect = null
                        activeMonsterDeathEffectPair = null
                        lastMonsterEffectFrameIndex = -1
                    }
                    val overlayLabel = if (overlay != null) " · 叠加 ${effectPair?.name} #$effectFrameIndex" else ""
                    frameStatus.text = "怪物动作帧 · ${pair.name} #$index · ${body.second.width}×${body.second.height}$overlayLabel" +
                        (overlayIssue?.let { " · 特效解码失败：$it" } ?: "")
                }
            } catch (error: Exception) {
                decodedBody?.first?.recycle()
                decodedOverlay?.first?.recycle()
                runOnUiThread {
                    if (sequence == currentLoadSequence) {
                        monsterPlaying = false
                        monsterEffectPlaying = false
                        activeMonsterDeathEffect = null
                        activeMonsterDeathEffectPair = null
                        lastMonsterEffectFrameIndex = -1
                        lastMonsterFrameIndex = -1
                        frameStatus.text = "怪物动作帧解码失败：${error.message}"
                        showFrame(selectedFrame)
                    }
                }
            }
        }
    }

    private fun renderFixedMagicFrame(spec: FixedMagicEffectSpec, index: Int) {
        val pair = magicLibraryPair(spec.library) ?: return
        val sequence = ++currentLoadSequence
        frameDecodeExecutor.execute {
            if (sequence != currentLoadSequence) return@execute
            try {
                val decoded = decodeCachedFrame(pair, index, WilLibrary.DEFAULT_MAX_FRAME_BYTES)
                if (sequence != currentLoadSequence) {
                    decoded.first.recycle()
                    return@execute
                }
                runOnUiThread {
                    if (sequence != currentLoadSequence || !magicPlaying) {
                        decoded.first.recycle()
                        return@runOnUiThread
                    }
                    val anchored = decoded.first to decoded.second.copy(
                        drawX = decoded.second.drawX + spec.drawOffsetX,
                        drawY = decoded.second.drawY + spec.drawOffsetY
                    )
                    replacePreviewBitmaps(anchored, null)
                    frameStatus.text = "${pair.name} 固定特效 · WIL 帧 $index · ${decoded.second.width}×${decoded.second.height} · 原版锚点偏移(${spec.drawOffsetX},${spec.drawOffsetY})"
                }
            } catch (error: Exception) {
                runOnUiThread {
                    if (sequence == currentLoadSequence) {
                        magicPlaying = false
                        lastMagicFrameIndex = -1
                        frameStatus.text = "${pair.name} 固定特效解码失败：${error.message}"
                    }
                }
            }
        }
    }

    private fun stepFrame(delta: Int) {
        stopMagicPlayback()
        stopMonsterPlayback()
        if (isHumSelected()) {
            val count = humModes[humModeIndex].frameCount
            humFrameIndex = (humFrameIndex + delta + count) % count
            resetHumClock()
            renderHumFrame(humFrameIndex)
        } else {
            showFrame(selectedFrame + delta)
        }
    }

    private fun updateFrameButtons() {
        updateHumLevelControls()
        if (isHumSelected()) {
            val count = humModes[humModeIndex].frameCount
            previousButton.isEnabled = count > 1
            nextButton.isEnabled = count > 1
            playButton.isEnabled = true
        } else {
            previousButton.isEnabled = selectedFrame > 0
            nextButton.isEnabled = selectedFrame < selectedFrameCount - 1
            playButton.isEnabled = false
        }
    }

    private fun decodeCachedFrame(
        pair: LibraryPair,
        index: Int,
        maxFrameBytes: Long = WilLibrary.DEFAULT_MAX_FRAME_BYTES
    ): Pair<Bitmap, WilLibrary.FrameInfo> {
        return wilLibraryHandleCache.withLibrary(pair.wil, pair.wix, maxFrameBytes) { library ->
            require(index in 0 until library.indexEntryCount) {
                "WIL index out of range: $index / ${library.indexEntryCount}"
            }
            require(library.hasImage(index)) { "WIL frame $index is an empty index slot" }
            val physicalOffset = library.frameInfo(index).offset
            // Different WIX slots may reference the same physical record. Key by
            // the record offset so one decoded bitmap is retained and budgeted once.
            val key = "${pair.wil.absolutePath}:${pair.wil.length()}:${pair.wil.lastModified()}:" +
                "${pair.wix.length()}:${pair.wix.lastModified()}:offset=$physicalOffset"
            frameCache.getOrLoadCopy(key) { library.decode(index) }
        }
    }

    private fun renderHumFrame(frameInAction: Int) {
        // Keep the action clock independent; if decoding is busy, render only the
        // newest requested frame once the current decode finishes.
        if (humPlaying && humDecodeInFlight) {
            pendingHumFrame = frameInAction
            return
        }
        val pair = libraries.getOrNull(selectedLibrary) ?: return
        if (!pair.name.equals("Hum", true)) return
        val frameInHumSet = currentHumFrameIndex(frameInAction)
        val sex = sexSelector.selectedItemPosition.coerceIn(0, 1)
        val dress = dressFeatureOptions.getOrNull(dressSelector.selectedItemPosition) ?: return
        val bodyRequest = HumBodyAssetResolver.resolve(dress, sex, frameInHumSet) ?: return
        val bodyPair = humBodyLibraryPairs[bodyRequest.librarySlot] ?: return
        val sequence = ++currentLoadSequence
        val decodeRequestId = ++humDecodeRequestId
        if (humPlaying) humDecodeInFlight = true
        frameStatus.text = "Hum ${humModes[humModeIndex].label} · 衣装 $dress · 方向 $humDirection · ${bodyRequest.relativeWilPath} #${bodyRequest.imageIndex}"
        updateFrameButtons()
        val hairStyle = hairStyleSelector.selectedItemPosition.coerceAtLeast(0)
        val hairIndex = HumLayerResolver.hairFrameIndex(hairStyle, sex, frameInHumSet, hairStyleCount)
        val hairPair = if (hairIndex != null) libraries.firstOrNull { it.name.equals("Hair", true) } else null
        val weaponSelection = weaponFeatureSelector.selectedItemPosition
        val weaponFeature = if (weaponSelection > 0) weaponFeatureOptions.getOrNull(weaponSelection - 1) else null
        val weaponRequest = weaponFeature?.let { WeaponAssetResolver.resolve(it, sex, frameInHumSet) }
        val weaponPair = weaponRequest?.let { request -> weaponLibraryPairs[request.librarySlot] }
        val weaponLayer = if (weaponPair != null) WeaponLayerOrder.layer(sex, frameInHumSet) else null
        frameDecodeExecutor.execute {
            if (sequence != currentLoadSequence) {
                runOnUiThread { finishHumDecode(decodeRequestId) }
                return@execute
            }
            var body: Pair<Bitmap, WilLibrary.FrameInfo>? = null
            var hair: Pair<Bitmap, WilLibrary.FrameInfo>? = null
            var weapon: Pair<Bitmap, WilLibrary.FrameInfo>? = null
            try {
                body = decodeCachedFrame(bodyPair, bodyRequest.imageIndex, WilLibrary.DEFAULT_MAX_FRAME_BYTES)
                if (sequence != currentLoadSequence) {
                    body.first.recycle()
                    runOnUiThread { finishHumDecode(decodeRequestId) }
                    return@execute
                }
                if (hairPair != null && hairIndex != null && hairPair.wil.length() > 1080L) {
                    try {
                        hair = decodeCachedFrame(hairPair, hairIndex, WilLibrary.DEFAULT_MAX_FRAME_BYTES)
                    } catch (_: Exception) {
                        hair = null
                    }
                }
                if (sequence != currentLoadSequence) {
                    body.first.recycle()
                    hair?.first?.recycle()
                    runOnUiThread { finishHumDecode(decodeRequestId) }
                    return@execute
                }
                if (weaponPair != null && weaponLayer != null && weaponPair.wil.length() > 1080L) {
                    try {
                        weapon = decodeCachedFrame(weaponPair, weaponRequest.imageIndex, WilLibrary.DEFAULT_MAX_FRAME_BYTES)
                    } catch (_: Exception) {
                        weapon = null
                    }
                }
                if (sequence != currentLoadSequence) {
                    body.first.recycle()
                    hair?.first?.recycle()
                    weapon?.first?.recycle()
                    runOnUiThread { finishHumDecode(decodeRequestId) }
                    return@execute
                }
                val bodyFrame = requireNotNull(body)
                val hairFrame = hair
                val weaponFrame = weapon
                runOnUiThread {
                    if (sequence != currentLoadSequence) {
                        bodyFrame.first.recycle()
                        hairFrame?.first?.recycle()
                        weaponFrame?.first?.recycle()
                        finishHumDecode(decodeRequestId)
                        return@runOnUiThread
                    }
                    replacePreviewBitmaps(bodyFrame, hairFrame, weaponFrame, weaponLayer)
                    finishHumDecode(decodeRequestId)
                    status.text = "Hum 动作预览 · 头发帧：${hairIndex?.toString() ?: "无"} · 武器帧：${weaponRequest?.imageIndex?.toString() ?: "无"} · WIL索引：600×dress + start + dir×(frame+skip) + frame；武器按原版 GetWWeaponImg 的 FileIdx 分支选库，WORDER 决定前后层"
                }
            } catch (error: Exception) {
                body?.first?.recycle()
                hair?.first?.recycle()
                weapon?.first?.recycle()
                runOnUiThread {
                    finishHumDecode(decodeRequestId)
                    if (sequence == currentLoadSequence) {
                        frameStatus.text = "Hum 帧解码失败：${error.message}"
                        status.text = "Hum 动作素材未能解码；请核对本机 Data/Hum.wil/.wix。"
                    }
                }
            }
        }
    }

    private fun finishHumDecode(requestId: Int) {
        if (requestId != humDecodeRequestId) return
        humDecodeInFlight = false
        val newestFrame = pendingHumFrame
        pendingHumFrame = null
        if (humPlaying && newestFrame != null) renderHumFrame(newestFrame)
    }

    private fun replacePreviewBitmaps(
        body: Pair<Bitmap, WilLibrary.FrameInfo>,
        hair: Pair<Bitmap, WilLibrary.FrameInfo>?,
        weapon: Pair<Bitmap, WilLibrary.FrameInfo>? = null,
        weaponLayer: WeaponDrawLayer? = null,
        overlay: Pair<Bitmap, WilLibrary.FrameInfo>? = null,
        overlayOffsetX: Int = 0,
        overlayOffsetY: Int = 0
    ) {
        // Ownership transfers to SwappyFrameView; it recycles bitmaps after GPU upload.
        preview.setFrames(
            body.first, body.second, hair?.first, hair?.second, weapon?.first, weapon?.second, weaponLayer,
            overlay?.first, overlay?.second, overlayOffsetX, overlayOffsetY
        )
    }

    private fun releaseCurrentBitmaps() {
        preview.clearFrames()
    }

    private fun showFrame(requestedIndex: Int) {
        val pair = libraries.getOrNull(selectedLibrary) ?: return
        if (selectedFrameCount <= 0) return
        val target = requestedIndex.coerceIn(0, selectedFrameCount - 1)
        val sequence = ++currentLoadSequence
        frameStatus.text = "正在解码帧 $target / ${selectedFrameCount - 1}…"
        updateFrameButtons()
        frameDecodeExecutor.execute {
            if (sequence != currentLoadSequence) return@execute
            try {
                WilLibrary(pair.wil, pair.wix).use { library ->
                    if (!library.hasImage(target)) {
                        runOnUiThread {
                            if (sequence == currentLoadSequence) {
                                selectedFrame = target
                                releaseCurrentBitmaps()
                                frameStatus.text = "帧 $target：WIX 空索引槽位"
                                updateFrameButtons()
                            }
                        }
                        return@execute
                    }
                    if (sequence != currentLoadSequence) return@execute
                    val decoded = decodeCachedFrame(pair, target)
                    val pixelData = IntArray(decoded.first.width * decoded.first.height)
                    decoded.first.getPixels(pixelData, 0, decoded.first.width, 0, 0, decoded.first.width, decoded.first.height)
                    var nonTransparentPixels = 0
                    var opaquePixels = 0
                    var nonBlackPixels = 0
                    for (pixel in pixelData) {
                        val alpha = pixel ushr 24
                        if (alpha > 0) nonTransparentPixels++
                        if (alpha == 255) opaquePixels++
                        if (alpha > 0 && (pixel and 0x00FFFFFF) != 0) nonBlackPixels++
                    }
                    Log.i(
                        "Mir2FrameDiag",
                        "SINGLE_DECODE seq=$sequence library=${pair.name} index=$target bitmap=${decoded.first.width}x${decoded.first.height} bytes=${decoded.first.allocationByteCount} infoOffset=${decoded.second.offset} draw=${decoded.second.drawX},${decoded.second.drawY} nonTransparent=$nonTransparentPixels opaque=$opaquePixels nonBlack=$nonBlackPixels"
                    )
                    if (sequence != currentLoadSequence) {
                        decoded.first.recycle()
                        return@execute
                    }
                    runOnUiThread {
                        if (sequence != currentLoadSequence) {
                            decoded.first.recycle()
                            return@runOnUiThread
                        }
                        Log.i("Mir2FrameDiag", "SINGLE_HANDOFF seq=$sequence library=${pair.name} index=$target bitmap=${decoded.first.width}x${decoded.first.height}")
                        replacePreviewBitmaps(decoded, null)
                        selectedFrame = target
                        frameStatus.text = "帧 $target / ${selectedFrameCount - 1}    ${decoded.second.width}×${decoded.second.height}    偏移 ${decoded.second.drawX},${decoded.second.drawY}"
                        updateFrameButtons()
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    if (sequence == currentLoadSequence) {
                        frameStatus.text = "帧 $target 解码失败：${error.message}"
                        updateFrameButtons()
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        stopHumPlayback()
        stopMagicPlayback()
        stopMonsterPlayback()
        currentLoadSequence++
        releaseCurrentBitmaps()
        frameDecodeExecutor.shutdownNow()
        frameCache.close()
        wilLibraryHandleCache.close()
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
