package com.ybmir2

import android.app.Activity
import android.os.Bundle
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
import com.ybmir2.ui.JoystickView

class MainDualPreviewActivity : Activity() {
    private val dataRoot = "/storage/emulated/0/mir2/Data"
    private lateinit var server: GameServer
    private lateinit var scene: SceneCanvas
    private var selectedAppr: Int? = null
    private var activeUid: Long? = null
    private var direction = 0
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bus = LocalNetBus()
        val dbc = DbcLoader()
        val loaded = dbc.load(dataRoot)
        server = GameServer(dbc, bus)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12, 12, 12, 12) }
        status = TextView(this).apply { textSize = 14f; text = if (loaded) "Monster.DB: ${dbc.monsterList.size} entities" else "Monster.DB: ${dbc.lastError}" }
        root.addView(status)
        val list = ListView(this)
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, dbc.monsterList.map { "${it.name}  (Appr=${it.appr})" })
        list.setOnItemClickListener { _, _, position, _ -> selectedAppr = dbc.monsterList[position].appr }
        root.addView(list, LinearLayout.LayoutParams(-1, 150))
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

        bus.onClientPacket = { packet -> runOnUiThread { scene.handlePacket(packet) } }
        bus.onServerPacket = { packet -> runOnUiThread { status.text = "Client -> Server: $packet" } }
        bus.sendToServer(com.ybmir2.engine.server.proto.MirPacket.ClientReady(1))
        setContentView(root)
    }
}
