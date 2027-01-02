package com.mir2.preview

import android.app.Activity
import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.opengl.GLUtils
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.min

/**
 * ES 3.0 preview surface. SwappyGL_swap is the only presentation/pacing path;
 * action frame indices remain owned by MainActivity's stateful original-source action clock.
 */
class SwappyFrameView(context: android.content.Context) : SurfaceView(context), SurfaceHolder.Callback {
    private data class FrameSet(
        val body: Bitmap,
        val bodyInfo: WilLibrary.FrameInfo,
        val hair: Bitmap?,
        val hairInfo: WilLibrary.FrameInfo?,
        val weapon: Bitmap?,
        val weaponInfo: WilLibrary.FrameInfo?,
        val weaponLayer: WeaponDrawLayer?,
        val overlay: Bitmap?,
        val overlayInfo: WilLibrary.FrameInfo?,
        val overlayOffsetX: Int,
        val overlayOffsetY: Int
    ) {
        fun recycle() {
            if (!body.isRecycled) body.recycle()
            hair?.takeIf { !it.isRecycled }?.recycle()
            weapon?.takeIf { !it.isRecycled }?.recycle()
            overlay?.takeIf { !it.isRecycled }?.recycle()
        }
    }

    private data class TextureFrame(
        val textureId: Int,
        val width: Int,
        val height: Int,
        val drawX: Int,
        val drawY: Int
    )

    private val frameLock = Object()
    @Volatile private var userScale = 1.0f

    fun setUserScale(value: Float) {
        userScale = value.coerceIn(0.2f, 5.0f)
        synchronized(frameLock) {
            redrawRequested = true
            frameLock.notifyAll()
        }
    }
    @Volatile private var running = false
    @Volatile private var viewportWidth = 1
    @Volatile private var viewportHeight = 1
    private var renderThread: Thread? = null
    private var pendingFrames: FrameSet? = null
    private var clearRequested = false
    private var redrawRequested = true

    init {
        holder.addCallback(this)
        setZOrderOnTop(false)
        isFocusable = true
    }

    fun setFrames(
        body: Bitmap,
        bodyInfo: WilLibrary.FrameInfo,
        hair: Bitmap?,
        hairInfo: WilLibrary.FrameInfo?,
        weapon: Bitmap? = null,
        weaponInfo: WilLibrary.FrameInfo? = null,
        weaponLayer: WeaponDrawLayer? = null,
        overlay: Bitmap? = null,
        overlayInfo: WilLibrary.FrameInfo? = null,
        overlayOffsetX: Int = 0,
        overlayOffsetY: Int = 0
    ) {
        val selection = ActiveFrameSetBudget.select(
            bodyBytes = body.allocationByteCount.toLong(),
            hairBytes = hair?.allocationByteCount?.toLong() ?: 0L,
            weaponBytes = weapon?.allocationByteCount?.toLong() ?: 0L,
            overlayBytes = overlay?.allocationByteCount?.toLong() ?: 0L
        )
        val keptHair = hair?.takeIf { hairInfo != null && selection.keepHair }
        val keptWeapon = weapon?.takeIf { weaponInfo != null && selection.keepWeapon }
        val keptOverlay = overlay?.takeIf { overlayInfo != null && selection.keepOverlay }
        if (hair != null && keptHair == null && !hair.isRecycled) hair.recycle()
        if (weapon != null && keptWeapon == null && !weapon.isRecycled) weapon.recycle()
        if (overlay != null && keptOverlay == null && !overlay.isRecycled) overlay.recycle()

        val dropped: FrameSet?
        synchronized(frameLock) {
            dropped = pendingFrames
            pendingFrames = FrameSet(
                body, bodyInfo, keptHair, hairInfo.takeIf { keptHair != null },
                keptWeapon, weaponInfo.takeIf { keptWeapon != null }, weaponLayer,
                keptOverlay, overlayInfo.takeIf { keptOverlay != null }, overlayOffsetX, overlayOffsetY
            )
            clearRequested = false
            redrawRequested = true
            frameLock.notifyAll()
        }
        dropped?.recycle()
    }

    fun clearFrames() {
        val dropped: FrameSet?
        synchronized(frameLock) {
            dropped = pendingFrames
            pendingFrames = null
            clearRequested = true
            redrawRequested = true
            frameLock.notifyAll()
        }
        dropped?.recycle()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        Log.i(TAG, "DIAG surfaceCreated valid=${holder.surface.isValid} size=${width}x${height}")
        if (renderThread?.isAlive == true) return
        running = true
        synchronized(frameLock) {
            redrawRequested = true
            frameLock.notifyAll()
        }
        renderThread = Thread({ renderLoop(holder.surface) }, "mir2-swappy-render").also { it.start() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        Log.i(TAG, "DIAG surfaceChanged format=$format viewport=${viewportWidth}x${viewportHeight}")
        synchronized(frameLock) {
            redrawRequested = true
            frameLock.notifyAll()
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        synchronized(frameLock) { frameLock.notifyAll() }
        val thread = renderThread
        var interrupted = false
        while (thread?.isAlive == true) {
            try {
                thread.join()
            } catch (_: InterruptedException) {
                interrupted = true
            }
        }
        if (interrupted) Thread.currentThread().interrupt()
        renderThread = null
        val dropped: FrameSet?
        synchronized(frameLock) {
            dropped = pendingFrames
            pendingFrames = null
        }
        dropped?.recycle()
    }

    private fun renderLoop(nativeSurface: Surface) {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        var program = 0
        var bodyTexture: TextureFrame? = null
        var hairTexture: TextureFrame? = null
        var weaponTexture: TextureFrame? = null
        var overlayTexture: TextureFrame? = null
        var currentWeaponLayer: WeaponDrawLayer? = null
        var swappyInitAttempted = false

        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            check(display != EGL14.EGL_NO_DISPLAY) { "eglGetDisplay failed" }
            val versions = IntArray(2)
            check(EGL14.eglInitialize(display, versions, 0, versions, 1)) { "eglInitialize failed" }

            val configAttributes = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, 0x0040, // EGL_OPENGL_ES3_BIT_KHR
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 0,
                EGL14.EGL_STENCIL_SIZE, 0,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val configCount = IntArray(1)
            check(EGL14.eglChooseConfig(display, configAttributes, 0, configs, 0, 1, configCount, 0) && configCount[0] > 0) {
                "No EGL ES3 config"
            }
            val config = configs[0] ?: error("EGL config is null")
            val contextAttributes = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttributes, 0)
            check(context != EGL14.EGL_NO_CONTEXT) { "eglCreateContext ES3 failed" }
            eglSurface = EGL14.eglCreateWindowSurface(display, config, nativeSurface, intArrayOf(EGL14.EGL_NONE), 0)
            check(eglSurface != EGL14.EGL_NO_SURFACE) { "eglCreateWindowSurface failed" }
            check(EGL14.eglMakeCurrent(display, eglSurface, eglSurface, context)) { "eglMakeCurrent failed" }
            Log.i(TAG, "DIAG EGL_READY version=${versions[0]}.${versions[1]} viewport=${viewportWidth}x${viewportHeight} surfaceValid=${nativeSurface.isValid}")

            swappyInitAttempted = true
            val activity = context() as? Activity
            if (activity != null) {
                val enabled = nativeInitSwappy(activity, nativeSurface)
                Log.i(TAG, "Swappy initialized; enabled=$enabled")
            } else {
                Log.w(TAG, "Swappy Activity context unavailable; native EGL swap fallback will be used")
            }

            program = createProgram()
            val vertexBuffer = ByteBuffer.allocateDirect(4 * 4 * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer()
            GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
            GLES30.glEnable(GLES30.GL_BLEND)
            // Android ARGB_8888 bitmaps are premultiplied before GLUtils uploads them.
            // Use premultiplied-alpha blending to avoid dark fringes around WIL sprites.
            GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)

            while (running && nativeSurface.isValid) {
                var nextFrames: FrameSet? = null
                var clearNow = false
                var shouldExit = false
                synchronized(frameLock) {
                    while (running && pendingFrames == null && !clearRequested && !redrawRequested) {
                        try {
                            frameLock.wait()
                        } catch (_: InterruptedException) {
                            Thread.currentThread().interrupt()
                            running = false
                        }
                    }
                    if (!running) {
                        shouldExit = true
                    } else {
                        nextFrames = pendingFrames
                        pendingFrames = null
                        clearNow = clearRequested
                        clearRequested = false
                        redrawRequested = false
                    }
                }
                if (shouldExit) break

                // Do not clear the Surface buffer while waiting for new work.
                // SurfaceView buffers are recycled by the producer queue; clearing
                // before wait can expose an empty frame while the render thread sleeps.
                GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
                GLES30.glClearColor(0.16f, 0.145f, 0.12f, 1f)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

                if (clearNow) {
                    deleteTexture(bodyTexture)
                    deleteTexture(hairTexture)
                    deleteTexture(weaponTexture)
                    deleteTexture(overlayTexture)
                    bodyTexture = null
                    hairTexture = null
                    weaponTexture = null
                    overlayTexture = null
                    currentWeaponLayer = null
                }
                if (nextFrames != null) {
                    deleteTexture(bodyTexture)
                    deleteTexture(hairTexture)
                    deleteTexture(weaponTexture)
                    deleteTexture(overlayTexture)
                    bodyTexture = null
                    hairTexture = null
                    weaponTexture = null
                    overlayTexture = null
                    val set = nextFrames!!
                    currentWeaponLayer = set.weaponLayer
                    try {
                        bodyTexture = uploadTexture(set.body, set.bodyInfo)
                        Log.i(TAG, "DIAG BODY_TEXTURE id=${bodyTexture?.textureId} size=${bodyTexture?.width}x${bodyTexture?.height} glError=0x${Integer.toHexString(GLES30.glGetError())}")
                        if (set.hair != null && set.hairInfo != null) {
                            hairTexture = uploadTexture(set.hair, set.hairInfo)
                        }
                        if (set.weapon != null && set.weaponInfo != null) {
                            weaponTexture = uploadTexture(set.weapon, set.weaponInfo)
                        }
                        if (set.overlay != null && set.overlayInfo != null) {
                            overlayTexture = uploadTexture(
                                set.overlay, set.overlayInfo, set.overlayOffsetX, set.overlayOffsetY
                            )
                        }
                    } catch (error: Exception) {
                        Log.e(TAG, "Texture upload failed", error)
                    } finally {
                        set.recycle()
                    }
                }

                if (bodyTexture != null) {
                    Log.d(TAG, "DIAG DRAW bodyTexture=${bodyTexture.textureId} viewport=${viewportWidth}x${viewportHeight} layers=${listOfNotNull(bodyTexture, hairTexture, weaponTexture, overlayTexture).size}")
                    drawLayers(
                        program, vertexBuffer, bodyTexture, hairTexture, weaponTexture, currentWeaponLayer,
                        overlayTexture, viewportWidth, viewportHeight
                    )
                    // Read one pixel from the expected body center before swap. This
                    // distinguishes a valid GL command stream from pixels reaching the
                    // EGL back buffer without changing animation timing or frame indices.
                    val scanLeft = (viewportWidth / 2f + (bodyTexture.drawX - (bodyTexture.drawX + bodyTexture.width / 2f)) * userScale)
                        .toInt().coerceIn(0, viewportWidth - 1)
                    val scanTop = (viewportHeight / 2f - (bodyTexture.drawY + bodyTexture.height / 2f) * userScale)
                        .toInt().coerceIn(0, viewportHeight - 1)
                    val scanWidth = (bodyTexture.width * userScale).toInt().coerceAtLeast(1)
                        .coerceAtMost(viewportWidth - scanLeft)
                    val scanHeight = (bodyTexture.height * userScale).toInt().coerceAtLeast(1)
                        .coerceAtMost(viewportHeight - scanTop)
                    val scan = ByteBuffer.allocateDirect(scanWidth * scanHeight * 4).order(ByteOrder.nativeOrder())
                    GLES30.glReadPixels(
                        scanLeft, viewportHeight - scanTop - scanHeight, scanWidth, scanHeight,
                        GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, scan
                    )
                    var changedPixels = 0
                    var firstChanged = -1
                    var sampleR = 0
                    var sampleG = 0
                    var sampleB = 0
                    var sampleA = 0
                    for (pixel in 0 until scanWidth * scanHeight) {
                        val offset = pixel * 4
                        val red = scan.get(offset).toInt() and 0xff
                        val green = scan.get(offset + 1).toInt() and 0xff
                        val blue = scan.get(offset + 2).toInt() and 0xff
                        val alpha = scan.get(offset + 3).toInt() and 0xff
                        if (red != 41 || green != 37 || blue != 31) {
                            if (firstChanged < 0) {
                                firstChanged = pixel
                                sampleR = red; sampleG = green; sampleB = blue; sampleA = alpha
                            }
                            changedPixels++
                        }
                    }
                    Log.i(TAG, "DIAG FRAMEBUFFER_SCAN rect=$scanLeft,$scanTop ${scanWidth}x${scanHeight} changed=$changedPixels/${scanWidth * scanHeight} first=$firstChanged rgba=$sampleR,$sampleG,$sampleB,$sampleA")
                    val drawError = GLES30.glGetError()
                    Log.i(TAG, "DIAG DRAW_RESULT bodyTexture=${bodyTexture.textureId} glError=0x${Integer.toHexString(drawError)}")
                }
                if (!nativeSwap()) {
                    Log.e(TAG, "DIAG SWAP_FAILED glEglError=0x${Integer.toHexString(EGL14.eglGetError())}")
                    break
                }
            }
        } catch (error: Exception) {
            Log.e(TAG, "OpenGL ES 3.0 preview renderer failed", error)
        } finally {
            synchronized(frameLock) {
                pendingFrames?.recycle()
                pendingFrames = null
            }
            deleteTexture(bodyTexture)
            deleteTexture(hairTexture)
            deleteTexture(weaponTexture)
            deleteTexture(overlayTexture)
            if (program != 0) GLES30.glDeleteProgram(program)
            if (swappyInitAttempted) {
                try { nativeDestroySwappy() } catch (_: Exception) { }
            }
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, eglSurface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
            }
        }
    }

    private fun context(): android.content.Context = getContext()

    private fun uploadTexture(
        bitmap: Bitmap,
        info: WilLibrary.FrameInfo,
        drawOffsetX: Int = 0,
        drawOffsetY: Int = 0
    ): TextureFrame {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        check(ids[0] != 0) { "glGenTextures failed" }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        return TextureFrame(
            ids[0], bitmap.width, bitmap.height,
            info.drawX + drawOffsetX, info.drawY + drawOffsetY
        )
    }

    private fun drawLayers(
        program: Int,
        buffer: FloatBuffer,
        body: TextureFrame,
        hair: TextureFrame?,
        weapon: TextureFrame?,
        weaponLayer: WeaponDrawLayer?,
        overlay: TextureFrame?,
        width: Int,
        height: Int
    ) {
        val minX = minOf(0, body.drawX, hair?.drawX ?: 0, weapon?.drawX ?: 0, overlay?.drawX ?: 0)
        val minY = minOf(0, body.drawY, hair?.drawY ?: 0, weapon?.drawY ?: 0, overlay?.drawY ?: 0)
        val maxX = maxOf(
            body.drawX + body.width,
            hair?.let { it.drawX + it.width } ?: 0,
            weapon?.let { it.drawX + it.width } ?: 0,
            overlay?.let { it.drawX + it.width } ?: 0
        )
        val maxY = maxOf(
            body.drawY + body.height,
            hair?.let { it.drawY + it.height } ?: 0,
            weapon?.let { it.drawY + it.height } ?: 0,
            overlay?.let { it.drawY + it.height } ?: 0
        )
        val contentWidth = (maxX - minX).coerceAtLeast(1)
        val contentHeight = (maxY - minY).coerceAtLeast(1)
        val fitScale = min(width.toFloat() / contentWidth, height.toFloat() / contentHeight).coerceAtMost(2f)
        val scale = fitScale * userScale
        val originX = (width - contentWidth * scale) / 2f
        val originY = (height - contentHeight * scale) / 2f
        Log.i(
            TAG,
            "DIAG DRAW_GEOMETRY body=${body.width}x${body.height} draw=${body.drawX},${body.drawY} bounds=${minX},${minY}..${maxX},${maxY} scale=$scale viewport=${width}x${height} origin=$originX,$originY"
        )
        GLES30.glUseProgram(program)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        if (weapon != null && weaponLayer == WeaponDrawLayer.BEHIND_BODY) {
            drawTexture(buffer, weapon, originX, originY, minX, minY, scale, width, height)
        }
        drawTexture(buffer, body, originX, originY, minX, minY, scale, width, height)
        if (hair != null) {
            drawTexture(buffer, hair, originX, originY, minX, minY, scale, width, height)
        }
        if (weapon != null && weaponLayer == WeaponDrawLayer.FRONT_OF_HAIR) {
            drawTexture(buffer, weapon, originX, originY, minX, minY, scale, width, height)
        }
        // Actor-owned DrawEff/TNormalDrawEffect overlays are rendered after the body.
        if (overlay != null) {
            drawTexture(buffer, overlay, originX, originY, minX, minY, scale, width, height)
        }
    }

    private fun drawTexture(
        buffer: FloatBuffer,
        frame: TextureFrame,
        originX: Float,
        originY: Float,
        minX: Int,
        minY: Int,
        scale: Float,
        viewportWidth: Int,
        viewportHeight: Int
    ) {
        val leftPx = originX + (frame.drawX - minX) * scale
        val topPx = originY + (frame.drawY - minY) * scale
        val rightPx = leftPx + frame.width * scale
        val bottomPx = topPx + frame.height * scale
        val left = 2f * leftPx / viewportWidth - 1f
        val right = 2f * rightPx / viewportWidth - 1f
        val top = 1f - 2f * topPx / viewportHeight
        val bottom = 1f - 2f * bottomPx / viewportHeight
        buffer.clear()
        buffer.put(floatArrayOf(
            left, bottom, 0f, 1f,
            right, bottom, 1f, 1f,
            left, top, 0f, 0f,
            right, top, 1f, 0f
        ))
        buffer.position(0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, frame.textureId)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, buffer)
        buffer.position(2)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, buffer)
        buffer.position(0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun createProgram(): Int {
        val vertexSource = """
            #version 300 es
            layout(location = 0) in vec2 aPosition;
            layout(location = 1) in vec2 aTexCoord;
            out vec2 vTexCoord;
            void main() {
                gl_Position = vec4(aPosition, 0.0, 1.0);
                vTexCoord = aTexCoord;
            }
        """.trimIndent()
        val fragmentSource = """
            #version 300 es
            precision mediump float;
            in vec2 vTexCoord;
            uniform sampler2D uTexture;
            out vec4 fragColor;
            void main() {
                fragColor = texture(uTexture, vTexCoord);
            }
        """.trimIndent()
        val vertex = compileShader(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fragment = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vertex)
        GLES30.glAttachShader(program, fragment)
        GLES30.glLinkProgram(program)
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        GLES30.glDeleteShader(vertex)
        GLES30.glDeleteShader(fragment)
        check(status[0] == GLES30.GL_TRUE) { "Program link failed: ${GLES30.glGetProgramInfoLog(program)}" }
        GLES30.glUseProgram(program)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uTexture"), 0)
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        check(status[0] == GLES30.GL_TRUE) { "Shader compile failed: ${GLES30.glGetShaderInfoLog(shader)}" }
        return shader
    }

    private fun deleteTexture(frame: TextureFrame?) {
        if (frame != null && frame.textureId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(frame.textureId), 0)
        }
    }

    private external fun nativeInitSwappy(activity: Activity, surface: Surface): Boolean
    private external fun nativeSwap(): Boolean
    private external fun nativeDestroySwappy()

    companion object {
        private const val TAG = "Mir2SwappyPreview"
        init { System.loadLibrary("mir2preview") }
    }
}
