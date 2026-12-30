package com.ybmir2.preview.engine

import com.ybmir2.preview.engine.client.actor.ActorAgent
import com.ybmir2.preview.engine.client.net.LocalMessageBus
import com.ybmir2.preview.engine.scheduler.ActorState
import com.ybmir2.preview.engine.scheduler.GameScheduler
import com.ybmir2.preview.engine.scheduler.PreviewAction

/**
 * Wires the in-process scheduler ("server side") to client actor state through
 * the local message bus. Rendering is deliberately delegated to a later,
 * evidence-gated scene adapter.
 */
class PreviewEngineCoordinator : AutoCloseable {
    private val lock = Any()
    private val bus = LocalMessageBus()
    private val actors = LinkedHashMap<Long, ActorAgent>()
    private val subscription: AutoCloseable
    val scheduler: GameScheduler

    init {
        subscription = bus.subscribe { command ->
            synchronized(lock) {
                val agent = actors[command.state.uid]
                if (agent == null) {
                    actors[command.state.uid] = ActorAgent(command.state)
                } else {
                    agent.apply(command)
                }
            }
        }
        scheduler = GameScheduler(bus::dispatch)
    }

    fun spawn(isPlayer: Boolean, appr: Int, direction: Int = 0): ActorState =
        scheduler.spawnActor(isPlayer, appr, direction)

    fun turn(uid: Long, direction: Int): ActorState? =
        scheduler.changeDirection(uid, direction)

    fun act(uid: Long, action: PreviewAction, direction: Int? = null): ActorState? =
        scheduler.sendAction(uid, action, direction)

    fun actorState(uid: Long): ActorState? = synchronized(lock) {
        actors[uid]?.state
    }

    fun remove(uid: Long): Boolean {
        val removedFromScheduler = scheduler.removeActor(uid)
        val removedFromClient = synchronized(lock) { actors.remove(uid) != null }
        return removedFromScheduler || removedFromClient
    }

    override fun close() {
        subscription.close()
        scheduler.clear()
        synchronized(lock) {
            actors.clear()
        }
    }
}
