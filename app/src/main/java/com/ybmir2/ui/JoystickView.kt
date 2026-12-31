package com.ybmir2.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Eight-way touch direction pad; emits direction indices only, never frame indices. */
class JoystickView(context: Context, private val onDirection: (Int) -> Unit) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var active = false
    private var direction = 0

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(width, height) * 0.42f
        paint.color = 0x553F83B5
        canvas.drawCircle(cx, cy, radius, paint)
        paint.color = 0xFFB8D8F0.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        canvas.drawCircle(cx, cy, radius, paint)
        paint.style = Paint.Style.FILL
        val angle = direction * (Math.PI / 4.0) - Math.PI / 2.0
        canvas.drawCircle(cx + cos(angle).toFloat() * radius * 0.58f,
            cy + sin(angle).toFloat() * radius * 0.58f, radius * 0.19f, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                active = true
                val dx = event.x - width / 2f
                val dy = event.y - height / 2f
                val angle = atan2(dy, dx) + Math.PI / 2.0
                val sector = Math.round(angle / (Math.PI / 4.0)).toInt()
                direction = ((sector % 8) + 8) % 8
                onDirection(direction)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (active) {
                    active = false
                    performClick()
                }
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
