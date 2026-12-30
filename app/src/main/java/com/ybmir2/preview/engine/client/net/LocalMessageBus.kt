package com.ybmir2.preview.engine.client.net

import com.ybmir2.preview.engine.scheduler.ActorCommand
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Typed in-memory transport for the preview engine. Subscribers can detach
 * with the returned handle; callbacks are invoked on the dispatching thread.
 */
class LocalMessageBus {
    private val receivers = CopyOnWriteArrayList<(ActorCommand) -> Unit>()

    fun subscribe(receiver: (ActorCommand) -> Unit): AutoCloseable {
        receivers += receiver
        return AutoCloseable { receivers -= receiver }
    }

    fun dispatch(command: ActorCommand) {
        receivers.forEach { it(command) }
    }

    fun subscriberCount(): Int = receivers.size
}
