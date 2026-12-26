package com.dongyimanhuang.engine.ui

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.TextView
import com.dongyimanhuang.engine.R
import com.dongyimanhuang.engine.anim.AnimGroup
import com.dongyimanhuang.engine.render.EntityRenderer
import com.dongyimanhuang.engine.render.EntitySpriteView

class EntityPreviewItemView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {
    private val sprite: EntitySpriteView
    private val title: TextView
    private var renderer: EntityRenderer? = null

    init {
        LayoutInflater.from(context).inflate(R.layout.entity_preview_item, this, true)
        sprite = findViewById(R.id.entity_sprite)
        title = findViewById(R.id.entity_title)
    }

    fun bind(group: AnimGroup, speed: Float) {
        unbind()
        title.text = group.groupTitle
        renderer = EntityRenderer(group) { frame -> sprite.frame = frame }.also {
            it.setSpeed(speed)
        }
    }

    fun tick(deltaMs: Long) { renderer?.tick(deltaMs) }
    fun setSpeed(speed: Float) { renderer?.setSpeed(speed) }

    fun unbind() {
        renderer?.reset()
        renderer = null
        sprite.frame = null
    }
}
