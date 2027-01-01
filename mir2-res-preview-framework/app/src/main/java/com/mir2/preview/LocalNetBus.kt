package com.mir2.preview

/**
 * In-process transport boundary used to simulate the server/client network.
 * It forwards only typed business commands; frame indices, frame timing, WIL
 * paths and asset offsets are intentionally absent from the envelope.
 */
class LocalNetBus(
    private val clientReceiver: (GameCommand, Long) -> Unit
) {
    fun send(command: GameCommand, nowMs: Long) {
        clientReceiver(command, nowMs)
    }
}
