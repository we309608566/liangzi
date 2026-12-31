package com.ybmir2.engine.client.net

import com.ybmir2.engine.server.proto.MirPacket
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalNetBusTest {
    @Test
    fun serverPacketIsDeliveredOnlyToClientEndpoint() {
        val bus = LocalNetBus()
        var clientPacket: MirPacket? = null
        var serverPacket: MirPacket? = null
        bus.onClientPacket = { clientPacket = it }
        bus.onServerPacket = { serverPacket = it }

        val packet = MirPacket.ActorMoveDir(uid = 1001L, dir = 3)
        bus.sendToClient(packet)

        assertEquals(packet, clientPacket)
        assertEquals(null, serverPacket)
    }

    @Test
    fun clientPacketIsDeliveredOnlyToServerEndpoint() {
        val bus = LocalNetBus()
        var clientPacket: MirPacket? = null
        var serverPacket: MirPacket? = null
        bus.onClientPacket = { clientPacket = it }
        bus.onServerPacket = { serverPacket = it }

        val packet = MirPacket.ClientReady(protocolVersion = 1)
        bus.sendToServer(packet)

        assertEquals(null, clientPacket)
        assertEquals(packet, serverPacket)
    }
}
