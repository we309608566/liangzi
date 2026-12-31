package com.ybmir2.engine.server.proto

enum class ActionId { IDLE, WALK, ATTACK, DEATH }

sealed interface MirPacket {
    data class SpawnActor(val uid: Long, val isPlayer: Boolean, val appr: Int, val dir: Int, val action: ActionId) : MirPacket
    data class ActorMoveDir(val uid: Long, val dir: Int) : MirPacket
    data class ActorSetAction(val uid: Long, val action: ActionId, val dir: Int) : MirPacket
    data class ClientReady(val protocolVersion: Int) : MirPacket
}
