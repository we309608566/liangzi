package com.ybmir2.preview.ui

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet

class PreviewGLView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {
    init { setEGLContextClientVersion(2); setRenderer(object : Renderer {
        override fun onSurfaceCreated(gl: javax.microedition.khronos.opengles.GL10?, config: javax.microedition.khronos.egl.EGLConfig?) = Unit
        override fun onSurfaceChanged(gl: javax.microedition.khronos.opengles.GL10?, width: Int, height: Int) = Unit
        override fun onDrawFrame(gl: javax.microedition.khronos.opengles.GL10?) { gl?.glClearColor(0.08f,0.08f,0.10f,1f); gl?.glClear(javax.microedition.khronos.opengles.GL10.GL_COLOR_BUFFER_BIT) }
    }); renderMode = RENDERMODE_CONTINUOUSLY }
}
