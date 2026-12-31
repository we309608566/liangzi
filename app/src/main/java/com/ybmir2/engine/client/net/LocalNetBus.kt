package com.ybmir2.engine.client.net

import com.ybmir2.engine.server.proto.MirPacket

/** In-process transport boundary; server and client only exchange protocol packets. */
class LocalNetBus {
    var onClientPacket: ((MirPacket) -> Unit)? = null
    var onServerPacket: ((MirPacket) -> Unit)? = null

    fun sendToClient(packet: MirPacket) { onClientPacket?.invoke(packet) }
    fun sendToServer(packet: MirPacket) { onServerPacket?.invoke(packet) }
}
