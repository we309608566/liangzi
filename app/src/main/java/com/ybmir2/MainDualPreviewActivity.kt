package com.ybmir2

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import com.ybmir2.engine.client.net.LocalNetBus
import com.ybmir2.engine.client.scene.SceneCanvas
import com.ybmir2.engine.server.GameServer
import com.ybmir2.engine.server.db.DbcLoader
import com.ybmir2.engine.server.proto.ActionId
import com.ybmir2.engine.server.proto.MirPacket
import com.ybmir2.ui.JoystickView

class MainDualPreviewActivity : Activity() {
    private val dataRoot = "/storage/emulated/0/mir2/Data"
    private val dbc = DbcLoader()
    private lateinit var server: GameServer
    private lateinit var scene: SceneCanvas
    private lateinit var status: TextView
    private lateinit var entityList: ListView
    private var selectedAppr: Int? = null
    private var activeUid: Long? = null
    private var direction = 0
    private lateinit var entityAdapter: ArrayAdapter<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bus = LocalNetBus()
        server = GameServer(dbc, bus)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12, 12, 12, 12) }
        status = TextView(this).apply { textSize = 14f }
        root.addView(status)
        root.addView(Button(this).apply {
            text = "授权访问 /storage/emulated/0/mir2"
            setOnClickListener { requestDataAccess() }
        })
        entityList = ListView(this)
        entityAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, mutableListOf())
        entityList.adapter = entityAdapter
        entityList.setOnItemClickListener { _, _, position, _ ->
            selectedAppr = dbc.monsterList.getOrNull(position)?.appr
        }
        root.addView(entityList, LinearLayout.LayoutParams(-1, 150))
        scene = SceneCanvas(this)
        root.addView(scene, LinearLayout.LayoutParams(-1, 0, 1f))

        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        fun button(label: String, action: () -> Unit) {
            controls.addView(Button(this).apply { text = label; setOnClickListener { action() } })
        }
        button("生成") { selectedAppr?.let { activeUid = server.spawnActor(false, it, direction) } }
        button("站立") { activeUid?.let { server.setActorAction(it, false, direction, ActionId.IDLE) } }
        button("行走") { activeUid?.let { server.setActorAction(it, false, direction, ActionId.WALK) } }
        button("攻击") { activeUid?.let { server.setActorAction(it, false, direction, ActionId.ATTACK) } }
        root.addView(controls)

        val joystick = JoystickView(this) { newDirection ->
            direction = newDirection
            activeUid?.let { server.changeActorDir(it, false, newDirection) }
        }
        root.addView(joystick, LinearLayout.LayoutParams(144, 144).apply { gravity = Gravity.CENTER })

        bus.onServerPacket = { packet -> runOnUiThread { status.text = "Client -> Server: $packet" } }
        bus.onClientPacket = { packet -> runOnUiThread { scene.handlePacket(packet) } }
        bus.sendToServer(MirPacket.ClientReady(1))
        setContentView(root)
        refreshDataAccessAndDb()
    }

    override fun onDestroy() {
        if (::scene.isInitialized) scene.release()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshDataAccessAndDb()
    }

    private fun hasDataAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
        else checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun requestDataAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
            }
            runCatching { startActivity(intent) }.onFailure {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), 4102)
        }
    }

    private fun refreshDataAccessAndDb() {
        if (!hasDataAccess()) {
            status.text = "尚未授权访问文件。请点击上方按钮，允许应用管理所有文件。"
            entityAdapter.clear()
            selectedAppr = null
            return
        }
        val loaded = dbc.load(dataRoot)
        entityAdapter.clear()
        entityAdapter.addAll(dbc.monsterList.map { "${it.name}  (Appr=${it.appr})" })
        status.text = if (loaded) "Monster.DB 已读取：${dbc.monsterList.size} 条\n来源：${dbc.loadedFrom}"
            else "Monster.DB 未读取：${dbc.lastError}"
    }
}
