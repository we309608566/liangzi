package com.ybmir2.preview.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** Single-frame inspection canvas. Full multi-layer scene composition is a later milestone. */
class MirSceneView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var frame: Bitmap? = null
    private var hotX = 0
    private var hotY = 0
    private var frameIndex = -1

    fun showFrame(bitmap: Bitmap, anchorX: Int, anchorY: Int, index: Int) {
        frame?.takeIf { it !== bitmap }?.recycle()
        frame = bitmap
        hotX = anchorX
        hotY = anchorY
        frameIndex = index
        invalidate()
    }

    fun clearFrame() {
        frame?.recycle()
        frame = null
        frameIndex = -1
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(28, 31, 29))
        val bitmap = frame
        if (bitmap == null || bitmap.isRecycled) {
            paint.color = Color.LTGRAY
            paint.textSize = 14f
            canvas.drawText("等待选择 WIL/WIX 图库", 20f, 36f, paint)
            return
        }
        val availableWidth = (width - paddingLeft - paddingRight).coerceAtLeast(1).toFloat()
        val availableHeight = (height - paddingTop - paddingBottom).coerceAtLeast(1).toFloat()
        val scale = minOf(availableWidth / bitmap.width, availableHeight / bitmap.height, 4f)
        val anchorScreenX = width / 2f
        val anchorScreenY = height / 2f
        val left = anchorScreenX - hotX * scale
        val top = anchorScreenY - hotY * scale
        canvas.drawBitmap(bitmap, null,
            RectF(left, top, left + bitmap.width * scale, top + bitmap.height * scale), paint)
        paint.color = Color.rgb(235, 195, 95)
        paint.strokeWidth = 1.5f
        canvas.drawLine(anchorScreenX - 7f, anchorScreenY, anchorScreenX + 7f, anchorScreenY, paint)
        canvas.drawLine(anchorScreenX, anchorScreenY - 7f, anchorScreenX, anchorScreenY + 7f, paint)
        paint.color = Color.LTGRAY
        paint.textSize = 12f
        canvas.drawText("WIL frame #$frameIndex  ${bitmap.width}×${bitmap.height}  hot($hotX,$hotY)", 12f, height - 12f, paint)
    }
}
