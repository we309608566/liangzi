package com.ybmir2.preview.renderer

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.IdentityHashMap

class MultiLayerCanvasRenderer {
    private val textures = IdentityHashMap<GLSprite, Int>()
    // Reused on the GL thread: avoid per-sprite direct-buffer and vertex-array allocations.
    private val vertexData = FloatArray(16)
    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(16 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var program = 0
    private var viewWidth = 1
    private var viewHeight = 1
    private var positionHandle = 0
    private var texCoordHandle = 0
    private var samplerHandle = 0

    fun onSurfaceCreated() {
        val vertex = """
            attribute vec2 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() { gl_Position = vec4(aPosition, 0.0, 1.0); vTexCoord = aTexCoord; }
        """.trimIndent()
        val fragment = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uTexture;
            void main() { gl_FragColor = texture2D(uTexture, vTexCoord); }
        """.trimIndent()
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertex)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragment)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs)
            GLES20.glAttachShader(it, fs)
            GLES20.glLinkProgram(it)
        }
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        check(status[0] == GLES20.GL_TRUE) { GLES20.glGetProgramInfoLog(program) }
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        texCoordHandle = GLES20.glGetAttribLocation(program, "aTexCoord")
        samplerHandle = GLES20.glGetUniformLocation(program, "uTexture")
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        textures.clear()
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
    }

    fun beginFrame() {
        GLES20.glClearColor(0.10f, 0.11f, 0.14f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glUseProgram(program)
        GLES20.glEnable(GLES20.GL_BLEND)
    }

    /**
     * Draws one sprite at its decoded WIL hotspot. Action-table hotspot offsets and
     * layer values remain attached to GLSprite, but are deliberately not interpreted
     * here: their sign/anchor convention and layer ordering require verified client
     * evidence. Callers' list order is therefore preserved by GLRenderSurfaceView.
     */
    fun drawSprite(sprite: GLSprite, centerX: Float = viewWidth / 2f, centerY: Float = viewHeight / 2f) {
        val texture = textures[sprite] ?: upload(sprite).also { textures[sprite] = it }
        val left = centerX - sprite.hotX
        val top = centerY - sprite.hotY
        val right = left + sprite.width
        val bottom = top + sprite.height
        // WIL decoded pixel rows are supplied in source order. The current
        // preview orientation is inverted relative to the client canvas, so
        // rotate the texture 180 degrees without modifying source RGBA bytes.
        val vertices = vertexData
        vertices[0] = clipX(left);  vertices[1] = clipY(bottom); vertices[2] = 1f; vertices[3] = 0f
        vertices[4] = clipX(right); vertices[5] = clipY(bottom); vertices[6] = 0f; vertices[7] = 0f
        vertices[8] = clipX(left);  vertices[9] = clipY(top);    vertices[10] = 1f; vertices[11] = 1f
        vertices[12] = clipX(right); vertices[13] = clipY(top);  vertices[14] = 0f; vertices[15] = 1f
        vertexBuffer.clear()
        vertexBuffer.put(vertices)
        vertexBuffer.position(0)
        val stride = 4 * 4
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, stride, vertexBuffer)
        GLES20.glEnableVertexAttribArray(positionHandle)
        vertexBuffer.position(2)
        GLES20.glVertexAttribPointer(texCoordHandle, 2, GLES20.GL_FLOAT, false, stride, vertexBuffer)
        GLES20.glEnableVertexAttribArray(texCoordHandle)
        if (sprite.blendMode == 1) GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        else GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(samplerHandle, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(texCoordHandle)
    }

    /** Call only on the GL thread, after the sprite is no longer referenced by frame caches. */
    fun releaseSprite(sprite: GLSprite) {
        val texture = textures.remove(sprite) ?: return
        GLES20.glDeleteTextures(1, intArrayOf(texture), 0)
    }

    /** Call on the GL thread when abandoning this renderer/context. */
    fun releaseAllTextures() {
        if (textures.isNotEmpty()) {
            val ids = textures.values.toIntArray()
            GLES20.glDeleteTextures(ids.size, ids, 0)
            textures.clear()
        }
    }

    private fun upload(sprite: GLSprite): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val pixels = ByteBuffer.allocateDirect(sprite.rgba.size).order(ByteOrder.nativeOrder())
        pixels.put(sprite.rgba).position(0)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, sprite.width, sprite.height,
            0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels
        )
        return id
    }

    private fun clipX(x: Float) = 2f * x / viewWidth - 1f
    private fun clipY(y: Float) = 1f - 2f * y / viewHeight

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        check(status[0] == GLES20.GL_TRUE) { GLES20.glGetShaderInfoLog(shader) }
        return shader
    }
}
