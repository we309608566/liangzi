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
import android.widget.TextView
import com.dongyimanhuang.engine.anim.HumAction
import com.dongyimanhuang.engine.anim.HumAddressing
import com.dongyimanhuang.engine.ui.CharacterView
import com.dongyimanhuang.engine.ui.ControlPanel
import com.dongyimanhuang.engine.wil.WilLibraryScanner
import com.dongyimanhuang.engine.wil.WilNativeHelper

class MainActivity : Activity(), Choreographer.FrameCallback {
    private lateinit var character: CharacterView
    private lateinit var diagnostic: TextView
    private var action = HumAction.Stand
    private var direction = 0
    private var speed = 1f
    private var lastFrameNanos = 0L
    private var frameLoop = false
    private var initialized = false
    private var initializing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = 5894 or 1024 or 512
        setContentView(R.layout.activity_main)
        character = findViewById(R.id.character_view)
        diagnostic = findViewById(R.id.tv_diagnostic)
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
        initializeHum()
    }

    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==41) {
            if(grantResults.firstOrNull()==android.content.pm.PackageManager.PERMISSION_GRANTED) initializeHum()
            else diagnostic.text="未获得素材读取权限"
        }
    }

    override fun onResume() {
        super.onResume()
        if(Build.VERSION.SDK_INT>=30 && Environment.isExternalStorageManager() && !initialized) initializeHum()
        if(initialized) startLoop()
    }

    override fun onPause() { stopLoop(); super.onPause() }

    private fun initializeHum() {
        if(initialized || initializing) return
        initializing = true
        Thread({
            val scanner=WilLibraryScanner(WilNativeHelper.rootPath)
            val paired=scanner.scan()
            val hum=runCatching { scanner.findUnique("Hum") }.getOrElse {
                Log.e("Mir2Diagnostics","Hum library ambiguity",it); null
            }
            val count=if(hum!=null) WilNativeHelper.count("Hum") else 0
            val info=if(count>0) WilNativeHelper.loadIndexInfo("Hum") else emptyMap()
            runOnUiThread {
                if(isFinishing || isDestroyed) return@runOnUiThread
                initializing = false
                Log.i("Mir2Diagnostics","paired libs="+paired.joinToString { it.stem }+" humPresent="+(hum!=null))
                Log.i("Mir2Diagnostics","Hum frames=$count indexInfoRows=${info.size}")
                when {
                    hum==null -> diagnostic.text="未找到唯一的 Data/Hum.wil + Hum.wix 配对"
                    count<=0 -> diagnostic.text="Hum 库存在，但 C++ 布局校验失败或帧数为 0"
                    info.isEmpty() -> diagnostic.text="Hum 帧数=$count，但索引锚点信息读取失败"
                    count<=189 -> diagnostic.text="Hum 帧数=$count；不足以覆盖当前待机/行走/跑步段（至少 190）"
                    else -> diagnostic.text="Hum 配对成功 · 帧数=$count · 锚点索引=${info.size}"
                }
                if(hum!=null && count>0 && info.isNotEmpty()) {
                    ControlPanel(findViewById(R.id.control_panel_root),
                        onAction={action=it;bindPlayer()},
                        onDirection={direction=it;bindPlayer()},
                        onSpeed={speed=it;character.setSpeed(it)},
                        onPlaying={character.setPlaying(it)})
                    bindPlayer()
                    initialized=true
                    startLoop()
                }
            }
        },"HumBootstrap").start()
    }

    private fun bindPlayer() {
        val segment=HumAddressing.segment(action,direction)
        character.bind(segment.start,segment.count,segment.loop,speed)
        Log.i("Mir2Diagnostics","bind action=$action direction=$direction start=${segment.start} count=${segment.count}")
    }

    private fun startLoop() {
        if(frameLoop || !initialized) return
        frameLoop=true;lastFrameNanos=0L
        Choreographer.getInstance().postFrameCallback(this)
    }
    private fun stopLoop() {
        if(!frameLoop)return
        frameLoop=false
        Choreographer.getInstance().removeFrameCallback(this)
    }
    override fun doFrame(frameTimeNanos:Long) {
        if(!frameLoop)return
        val delta=if(lastFrameNanos==0L)16L else ((frameTimeNanos-lastFrameNanos)/1_000_000L).coerceIn(0L,100L)
        lastFrameNanos=frameTimeNanos
        character.tick(delta)
        Choreographer.getInstance().postFrameCallback(this)
    }

    companion object {
        init { System.loadLibrary("mir2engine") }
        @JvmStatic private external fun nativeGetWilImageCount(root:String,library:String):Int
        @JvmStatic private external fun nativeGetWilIndexInfo(root:String,library:String):IntArray?
        @JvmStatic private external fun nativeDecodeWilImage(root:String,library:String,index:Int):IntArray?
        fun getWilImageCountNative(root:String,library:String)=nativeGetWilImageCount(root,library)
        fun getWilIndexInfoNative(root:String,library:String)=nativeGetWilIndexInfo(root,library)
        fun decodeWilImageNative(root:String,library:String,index:Int)=nativeDecodeWilImage(root,library,index)
    }
}
