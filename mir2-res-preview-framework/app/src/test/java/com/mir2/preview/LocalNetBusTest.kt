package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalNetBusTest {
    @Test
    fun forwardsOrderedBusinessCommandsAndTimestampWithoutFramePayload() {
        val received = mutableListOf<Pair<GameCommand, Long>>()
        val bus = LocalNetBus { command, nowMs -> received += command to nowMs }

        bus.send(GameCommand.SpawnEntity(7L, 1200), 100L)
        bus.send(GameCommand.MoveHum(2, running = false), 120L)
        bus.send(GameCommand.SetEntityState(0L, EntityKind.HUM, EntityState.ATTACKING), 130L)

        assertEquals(
            listOf(
                GameCommand.SpawnEntity(7L, 1200) to 100L,
                GameCommand.MoveHum(2, running = false) to 120L,
                GameCommand.SetEntityState(0L, EntityKind.HUM, EntityState.ATTACKING) to 130L
            ),
            received
        )
    }
}
