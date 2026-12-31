package com.ybmir2.engine.server

import com.ybmir2.engine.client.net.LocalNetBus
import com.ybmir2.engine.server.db.DbcLoader
import com.ybmir2.engine.server.proto.ActionId
import com.ybmir2.engine.server.proto.MirPacket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameServerProtocolTest {
    @Test
    fun spawnPacketCarriesBusinessStateButNoFrameSequence() {
        val bus = LocalNetBus()
        val received = mutableListOf<MirPacket>()
        bus.onClientPacket = { received += it }
        val server = GameServer(DbcLoader(), bus)

        val uid = server.spawnActor(isPlayer = false, appr = 160, rawDir = 3)

        assertEquals(1000L, uid)
        assertEquals(1, received.size)
        val packet = received.single()
        assertTrue(packet is MirPacket.SpawnActor)
        packet as MirPacket.SpawnActor
        assertEquals(160, packet.appr)
        assertEquals(3, packet.dir)
        assertEquals(ActionId.IDLE, packet.action)
    }

    @Test
    fun monsterDirectionIsRangeCheckedWithoutAssumingDirectionOrder() {
        val bus = LocalNetBus()
        val received = mutableListOf<MirPacket>()
        bus.onClientPacket = { received += it }
        val server = GameServer(DbcLoader(), bus)

        server.changeActorDir(uid = 1000L, isPlayer = false, rawDir = 7)

        assertEquals(MirPacket.ActorMoveDir(uid = 1000L, dir = 0), received.single())
    }

    @Test
    fun playerDirectionKeepsEightWayIndex() {
        val bus = LocalNetBus()
        val received = mutableListOf<MirPacket>()
        bus.onClientPacket = { received += it }
        val server = GameServer(DbcLoader(), bus)

        server.changeActorDir(uid = 1001L, isPlayer = true, rawDir = 7)

        assertEquals(MirPacket.ActorMoveDir(uid = 1001L, dir = 7), received.single())
    }
}
