package com.ybmir2.engine.server

import com.ybmir2.engine.client.net.LocalNetBus
import com.ybmir2.engine.server.db.DbcLoader
import com.ybmir2.engine.server.proto.ActionId
import com.ybmir2.engine.server.proto.MirPacket

class GameServer(private val dbc: DbcLoader, private val bus: LocalNetBus) {
    private var nextUid = 999L
    fun entities() = dbc.monsterList

    fun spawnActor(isPlayer: Boolean, appr: Int, rawDir: Int): Long {
        val uid = ++nextUid
        bus.sendToClient(MirPacket.SpawnActor(uid, isPlayer, appr, normalizeDir(isPlayer, rawDir), ActionId.IDLE))
        return uid
    }

    fun changeActorDir(uid: Long, isPlayer: Boolean, rawDir: Int) {
        bus.sendToClient(MirPacket.ActorMoveDir(uid, normalizeDir(isPlayer, rawDir)))
    }

    fun setActorAction(uid: Long, isPlayer: Boolean, rawDir: Int, action: ActionId) {
        bus.sendToClient(MirPacket.ActorSetAction(uid, action, normalizeDir(isPlayer, rawDir)))
    }

    private fun normalizeDir(isPlayer: Boolean, dir: Int) =
        if (isPlayer) dir and 7 else if (dir in 0..3) dir else 0
}
