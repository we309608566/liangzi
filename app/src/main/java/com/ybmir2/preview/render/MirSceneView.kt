package com.ybmir2.preview.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/** Temporary scene-canvas shell; real WIL layers are introduced in the renderer milestone. */
class MirSceneView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(28, 31, 29))
        paint.color = Color.rgb(115, 123, 112)
        paint.textSize = 16f
        canvas.drawText("Mir2 Scene Canvas", 20f, 36f, paint)
        paint.color = Color.LTGRAY
        paint.textSize = 12f
        canvas.drawText("等待真实 WIL/WIX 解码与图层接入", 20f, 60f, paint)
    }
}
