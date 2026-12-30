package com.ybmir2.preview.engine.client.actor

import com.ybmir2.preview.engine.scheduler.ActorCommand
import com.ybmir2.preview.engine.scheduler.ActorState

/**
 * Client-side actor state adapter. It intentionally does not invent frame
 * indices or instantiate a player until a verified action has been resolved.
 */
class ActorAgent(initial: ActorState) {
    @Volatile
    var state: ActorState = initial
        private set

    @Synchronized
    fun apply(command: ActorCommand): Boolean {
        if (command.state.uid != state.uid) return false
        if (command.sequence <= lastSequence) return false
        state = command.state
        lastSequence = command.sequence
        return true
    }

    @Volatile
    private var lastSequence: Long = 0L
}
