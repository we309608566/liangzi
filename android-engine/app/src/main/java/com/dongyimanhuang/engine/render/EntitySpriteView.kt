package com.dongyimanhuang.engine.render

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View

/** Draws an entity using the same px/py hotspot convention as the Hum canvas. */
class EntitySpriteView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val scene = CharacterCanvas()
    var frame: CharacterFrame? = null
        set(value) {
            field = value
            scene.body = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        scene.draw(canvas, width * 0.5f, height * 0.5f)
    }
}
