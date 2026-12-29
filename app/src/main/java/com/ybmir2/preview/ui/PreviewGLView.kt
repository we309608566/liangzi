package com.ybmir2.preview.ui

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.min
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** Immutable CPU-side layer snapshot. All layers in one call share the WIL hotspot anchor. */
data class SpriteLayerFrame(
    val layerOrdinal: Int,
    val width: Int,
    val height: Int,
    val hotX: Int,
    val hotY: Int,
    val rgba: ByteArray
) {
    init {
        require(width > 0 && height > 0)
        require(rgba.size.toLong() == width.toLong() * height.toLong() * 4L)
    }
}

class PreviewGLView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {
    private val previewRenderer = SpriteRenderer()

    init {
        setEGLContextClientVersion(2)
        setRenderer(previewRenderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    /** Compatibility entry point: render a single sprite using its own top-left origin. */
    fun showFrame(
        width: Int, height: Int, rgba: ByteArray,
        hotX: Int = 0, hotY: Int = 0, layerOrdinal: Int = 0
    ) {
        showLayers(listOf(SpriteLayerFrame(layerOrdinal, width, height, hotX, hotY, rgba)))
    }

    /** Layers are copied before crossing to the GL thread and composited in ascending ordinal. */
    fun showLayers(layers: List<SpriteLayerFrame>) {
        require(layers.isNotEmpty()) { "at least one sprite layer is required" }
        previewRenderer.setLayers(layers)
        requestRender()
    }

    override fun onResume() {
        super.onResume()
        requestRender()
    }

    private class SpriteRenderer : Renderer {
        @Volatile private var pending: List<SpriteLayerFrame>? = null
        private var uploaded: List<SpriteLayerFrame>? = null
        private val layerTextures = mutableListOf<Int>()
        private var program = 0
        private var framebuffer = 0
        private var compositionTexture = 0
        private var viewWidth = 1
        private var viewHeight = 1
        private var framebufferWidth = 0
        private var framebufferHeight = 0

        fun setLayers(layers: List<SpriteLayerFrame>) {
            pending = layers.sortedBy { it.layerOrdinal }.map { it.copy(rgba = it.rgba.copyOf()) }
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            val vertex = "attribute vec2 aPosition; attribute vec2 aUv; varying vec2 vUv; void main(){gl_Position=vec4(aPosition,0.0,1.0);vUv=aUv;}"
            val fragment = "precision mediump float; varying vec2 vUv; uniform sampler2D uTexture; void main(){gl_FragColor=texture2D(uTexture,vUv);}"
            program = linkProgram(vertex, fragment)
            // GL names belong to an EGL context; recreate all resources after context loss.
            layerTextures.clear()
            framebuffer = 0
            compositionTexture = 0
            framebufferWidth = 0
            framebufferHeight = 0
            uploaded = null
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFuncSeparate(
                GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA,
                GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA
            )
            GLES20.glClearColor(0.055f, 0.06f, 0.075f, 1f)
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            viewWidth = width.coerceAtLeast(1)
            viewHeight = height.coerceAtLeast(1)
            ensureFramebuffer()
        }

        override fun onDrawFrame(gl: GL10?) {
            val next = pending
            if (next != null && next !== uploaded) {
                uploadLayers(next)
                uploaded = next
            }
            val layers = uploaded
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
            GLES20.glViewport(0, 0, framebufferWidth, framebufferHeight)
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            if (!layers.isNullOrEmpty()) {
                val metrics = layers.map {
                    SpriteLayerMetrics(it.layerOrdinal, it.width, it.height, it.hotX, it.hotY)
                }
                val layout = SpriteLayerGeometry.layout(metrics)
                val scale = min(
                    framebufferWidth.toFloat() / layout.bounds.width,
                    framebufferHeight.toFloat() / layout.bounds.height
                )
                val offsetX = (framebufferWidth - layout.bounds.width * scale) / 2f
                val offsetY = (framebufferHeight - layout.bounds.height * scale) / 2f
                // Both lists are stably sorted by ordinal. Match by position, not
                // ordinal: multiple sprites may legitimately share one draw layer.
                layers.forEachIndexed { index, layer ->
                    val placement = layout.placements[index]
                    val left = offsetX + (placement.left - layout.bounds.left) * scale
                    val top = offsetY + (placement.top - layout.bounds.top) * scale
                    val right = offsetX + (placement.right - layout.bounds.left) * scale
                    val bottom = offsetY + (placement.bottom - layout.bounds.top) * scale
                    drawTexture(
                        layerTextures[index],
                        pixelToNdcX(left), pixelToNdcY(bottom),
                        pixelToNdcX(right), pixelToNdcY(top),
                        0f, 1f, 1f, 0f
                    )
                }
            }

            // Composite the transparent FBO over the preview background.
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, viewWidth, viewHeight)
            GLES20.glClearColor(0.055f, 0.06f, 0.075f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            drawTexture(compositionTexture, -1f, -1f, 1f, 1f, 0f, 0f, 1f, 1f)
        }

        private fun uploadLayers(layers: List<SpriteLayerFrame>) {
            while (layerTextures.size < layers.size) {
                val ids = IntArray(1)
                GLES20.glGenTextures(1, ids, 0)
                layerTextures += ids[0]
                configureTexture(ids[0])
            }
            while (layerTextures.size > layers.size) {
                val removed = layerTextures.removeAt(layerTextures.lastIndex)
                GLES20.glDeleteTextures(1, intArrayOf(removed), 0)
            }
            layers.forEachIndexed { index, layer ->
                val pixels = ByteBuffer.allocateDirect(layer.rgba.size).order(ByteOrder.nativeOrder())
                pixels.put(layer.rgba).position(0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, layerTextures[index])
                GLES20.glTexImage2D(
                    GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
                    layer.width, layer.height, 0, GLES20.GL_RGBA,
                    GLES20.GL_UNSIGNED_BYTE, pixels
                )
            }
        }

        private fun ensureFramebuffer() {
            if (framebuffer != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(framebuffer), 0)
            if (compositionTexture != 0) GLES20.glDeleteTextures(1, intArrayOf(compositionTexture), 0)
            val textureIds = IntArray(1)
            GLES20.glGenTextures(1, textureIds, 0)
            compositionTexture = textureIds[0]
            configureTexture(compositionTexture)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, compositionTexture)
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
                viewWidth, viewHeight, 0, GLES20.GL_RGBA,
                GLES20.GL_UNSIGNED_BYTE, null
            )
            val framebufferIds = IntArray(1)
            GLES20.glGenFramebuffers(1, framebufferIds, 0)
            framebuffer = framebufferIds[0]
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D, compositionTexture, 0
            )
            val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            check(status == GLES20.GL_FRAMEBUFFER_COMPLETE) {
                "GLES2 composition framebuffer incomplete: 0x" + status.toString(16)
            }
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            framebufferWidth = viewWidth
            framebufferHeight = viewHeight
        }

        private fun configureTexture(texture: Int) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }

        private fun pixelToNdcX(x: Float): Float = x * 2f / framebufferWidth - 1f
        private fun pixelToNdcY(y: Float): Float = 1f - y * 2f / framebufferHeight

        /** Coordinates are NDC; UV arguments are bottom-left and top-right corners. */
        private fun drawTexture(
            texture: Int,
            left: Float, bottom: Float, right: Float, top: Float,
            uLeft: Float, vBottom: Float, uRight: Float, vTop: Float
        ) {
            val vertices = floatArrayOf(
                left, bottom, uLeft, vBottom,
                right, bottom, uRight, vBottom,
                left, top, uLeft, vTop,
                right, top, uRight, vTop
            )
            val buffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer()
            buffer.put(vertices).position(0)
            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            val pos = GLES20.glGetAttribLocation(program, "aPosition")
            val uv = GLES20.glGetAttribLocation(program, "aUv")
            GLES20.glEnableVertexAttribArray(pos)
            GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 16, buffer)
            buffer.position(2)
            GLES20.glEnableVertexAttribArray(uv)
            GLES20.glVertexAttribPointer(uv, 2, GLES20.GL_FLOAT, false, 16, buffer)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(pos)
            GLES20.glDisableVertexAttribArray(uv)
        }

        private fun linkProgram(vs: String, fs: String): Int {
            fun compile(type: Int, source: String): Int {
                val shader = GLES20.glCreateShader(type)
                GLES20.glShaderSource(shader, source)
                GLES20.glCompileShader(shader)
                val status = IntArray(1)
                GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
                check(status[0] == GLES20.GL_TRUE) { GLES20.glGetShaderInfoLog(shader) }
                return shader
            }
            val vertex = compile(GLES20.GL_VERTEX_SHADER, vs)
            val fragment = compile(GLES20.GL_FRAGMENT_SHADER, fs)
            val result = GLES20.glCreateProgram()
            GLES20.glAttachShader(result, vertex)
            GLES20.glAttachShader(result, fragment)
            GLES20.glLinkProgram(result)
            val status = IntArray(1)
            GLES20.glGetProgramiv(result, GLES20.GL_LINK_STATUS, status, 0)
            check(status[0] == GLES20.GL_TRUE) { GLES20.glGetProgramInfoLog(result) }
            GLES20.glDeleteShader(vertex)
            GLES20.glDeleteShader(fragment)
            return result
        }
    }
}
