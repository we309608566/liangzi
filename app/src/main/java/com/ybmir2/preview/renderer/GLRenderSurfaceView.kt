package com.ybmir2.preview.renderer

import android.content.Context
import android.opengl.GLSurfaceView
import com.ybmir2.preview.playback.AnimationPlayer
import com.ybmir2.preview.playback.MirActionPlayer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class GLRenderSurfaceView(context: Context) : GLSurfaceView(context) {
    @Volatile private var frameTicker: ((Long) -> Int)? = null
    @Volatile private var frameSource: ((Int) -> List<GLSprite>)? = null
    @Volatile private var staticSprite: GLSprite? = null
    private val layerRenderer = MultiLayerCanvasRenderer()

    init {
        setEGLContextClientVersion(2)
        setRenderer(object : Renderer {
            private var lastFrameNanos = 0L

            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                layerRenderer.onSurfaceCreated()
                lastFrameNanos = System.nanoTime()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                layerRenderer.onSurfaceChanged(width, height)
            }

            override fun onDrawFrame(gl: GL10?) {
                val now = System.nanoTime()
                val deltaMs = if (lastFrameNanos == 0L) 0L else (now - lastFrameNanos) / 1_000_000L
                lastFrameNanos = now
                val frame = frameTicker?.invoke(deltaMs) ?: 0
                layerRenderer.beginFrame()
                frameSource?.invoke(frame)?.forEach(layerRenderer::drawSprite)
            }
        })
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    /** Binds one decoded diagnostic sprite without entering the semantic action player. */
    fun bindStaticSprite(sprite: GLSprite) {
        val previous = staticSprite
        staticSprite = sprite
        frameTicker = { 0 }
        frameSource = { listOfNotNull(staticSprite) }
        if (previous != null && previous !== sprite) {
            queueEvent { layerRenderer.releaseSprite(previous) }
        }
    }

    fun bindAnimation(animationPlayer: AnimationPlayer, source: (frameIndex: Int) -> List<GLSprite>) {
        val previous = staticSprite
        staticSprite = null
        if (previous != null) queueEvent { layerRenderer.releaseSprite(previous) }
        frameTicker = { deltaMs -> animationPlayer.tick(deltaMs) }
        frameSource = source
    }

    /** Binds one direction of an action to its raw WIL frame indices. */
    fun bindAction(
        actionPlayer: MirActionPlayer,
        direction: Int,
        source: (rawFrameIndex: Int) -> List<GLSprite>
    ) {
        val previous = staticSprite
        staticSprite = null
        if (previous != null) queueEvent { layerRenderer.releaseSprite(previous) }
        frameTicker = { deltaMs ->
            actionPlayer.tick(deltaMs)
            actionPlayer.rawFrameIndex(direction)
        }
        frameSource = source
    }

    /** Safe callback target for GroupResourceCache eviction notifications. */
    fun releaseEvictedSprites(sprites: List<GLSprite>) {
        if (sprites.isEmpty()) return
        queueEvent { sprites.forEach(layerRenderer::releaseSprite) }
    }

    fun releaseRendererTextures() {
        queueEvent { layerRenderer.releaseAllTextures() }
    }

    fun unbindAnimation() {
        frameTicker = null
        frameSource = null
        val previous = staticSprite
        staticSprite = null
        if (previous != null) queueEvent { layerRenderer.releaseSprite(previous) }
    }
}
