package com.ybmir2.preview.renderer

import android.content.Context
import android.opengl.GLSurfaceView
import com.ybmir2.preview.playback.AnimationPlayer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class GLRenderSurfaceView(context: Context) : GLSurfaceView(context) {
    @Volatile private var player: AnimationPlayer? = null
    @Volatile private var frameSource: ((Int) -> List<GLSprite>)? = null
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
                val activePlayer = player
                val frame = activePlayer?.tick(deltaMs) ?: 0
                layerRenderer.beginFrame()
                frameSource?.invoke(frame)?.forEach(layerRenderer::drawSprite)
            }
        })
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun bindAnimation(animationPlayer: AnimationPlayer, source: (frameIndex: Int) -> List<GLSprite>) {
        player = animationPlayer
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
        player = null
        frameSource = null
    }
}
