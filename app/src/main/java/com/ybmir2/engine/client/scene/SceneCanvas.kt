package com.ybmir2.engine.client.scene

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.ybmir2.engine.client.actor.ActorAgent
import com.ybmir2.engine.client.action.ActionDefine
import com.ybmir2.engine.server.proto.ActionId
import com.ybmir2.engine.server.proto.MirPacket

class SceneCanvas(context: Context) : SurfaceView(context), SurfaceHolder.Callback {
    private val actorLock = Any()
    private val actors = linkedMapOf<Long, ActorAgent>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    @Volatile private var running = false
    @Volatile private var released = false
    private var renderThread: Thread? = null

    init { holder.addCallback(this) }

    fun handlePacket(packet: MirPacket) {
        if (released) return
        synchronized(actorLock) {
            if (released) return
            when (packet) {
                is MirPacket.SpawnActor -> {
                    actors.remove(packet.uid)?.stop()
                    val actor = ActorAgent(packet.uid, packet.isPlayer, packet.appr, width / 2f, height / 2f)
                    actor.applyAction(packet.action.toClientAction(), packet.dir)
                    actors[packet.uid] = actor
                }
                is MirPacket.ActorMoveDir -> actors[packet.uid]?.setDirection(packet.dir)
                is MirPacket.ActorSetAction -> actors[packet.uid]?.applyAction(packet.action.toClientAction(), packet.dir)
                is MirPacket.ClientReady -> Unit
            }
        }
    }

    /** Stops animation callbacks and releases actor state when the owning Activity is destroyed. */
    fun release() {
        if (released) return
        released = true
        stopRenderThread()
        synchronized(actorLock) {
            actors.values.forEach { it.stop() }
            actors.clear()
        }
    }

    private fun stopRenderThread() {
        running = false
        val thread = renderThread
        thread?.interrupt()
        if (thread != null && thread !== Thread.currentThread()) {
            try {
                thread.join(1000)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        renderThread = null
    }

    private fun renderLoop() {
        while (running && !released) {
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) drawScene(canvas)
            } catch (_: IllegalArgumentException) {
                // Surface may be detached while the render thread is stopping.
            } catch (_: IllegalStateException) {
                // The holder can become invalid between surface callbacks and lockCanvas().
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: IllegalArgumentException) {
                        // Surface was detached before the frame could be posted.
                    } catch (_: IllegalStateException) {
                        // Holder is no longer in a state that accepts posted frames.
                    }
                }
            }
            try { Thread.sleep(16) } catch (_: InterruptedException) { break }
        }
    }

    private fun drawScene(canvas: Canvas) {
        canvas.drawColor(Color.rgb(22, 26, 30))
        val snapshot = synchronized(actorLock) { actors.values.sortedBy { it.y }.toList() }
        snapshot.forEach { actor ->
            paint.color = if (actor.isPlayer) Color.CYAN else Color.LTGRAY
            canvas.drawCircle(actor.x, actor.y, 20f, paint)
            paint.color = Color.WHITE
            paint.textSize = 22f
            canvas.drawText("Appr ${actor.appr}  frame ${actor.currentFrame ?: "?"}", actor.x + 28f, actor.y, paint)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        if (released || running) return
        running = true
        renderThread = Thread(::renderLoop, "Mir2-SceneRender").also { it.start() }
    }
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
    override fun surfaceDestroyed(holder: SurfaceHolder) { stopRenderThread() }

    private fun ActionId.toClientAction() = when (this) {
        ActionId.IDLE -> ActionDefine.IDLE
        ActionId.WALK -> ActionDefine.WALK
        ActionId.ATTACK -> ActionDefine.ATTACK
        ActionId.DEATH -> ActionDefine.DEATH
    }
}
