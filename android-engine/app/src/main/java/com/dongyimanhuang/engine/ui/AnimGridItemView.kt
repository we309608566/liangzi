package com.dongyimanhuang.engine.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.dongyimanhuang.engine.R
import com.dongyimanhuang.engine.anim.AnimGroup
import com.dongyimanhuang.engine.anim.AnimPlayer
import com.dongyimanhuang.engine.wil.WilNativeHelper

class AnimGridItemView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) :
    FrameLayout(ctx, attrs) {
    private val image: ImageView
    private val label: TextView
    private var group: AnimGroup? = null
    private var player: AnimPlayer? = null
    private var generation = 0
    private var lastRequestedFrame = -1
    private var decodePending = false

    init {
        LayoutInflater.from(context).inflate(R.layout.anim_grid_item, this, true)
        image = findViewById(R.id.iv_preview)
        label = findViewById(R.id.tv_label)
    }

    fun bind(value: AnimGroup, speed: Float) {
        generation++
        lastRequestedFrame = -1
        decodePending = false
        image.setImageDrawable(null)
        group = value
        player = AnimPlayer(value).also { it.speed = speed }
        label.text = value.groupTitle
    }

    fun unbind() {
        generation++
        group = null
        player = null
        lastRequestedFrame = -1
        decodePending = false
        image.setImageDrawable(null)
    }

    fun setSpeed(speed: Float) { player?.speed = speed }
    fun resetAnimation() { player?.reset(); lastRequestedFrame = -1 }

    fun tick(deltaMs: Long) {
        val g = group ?: return
        val p = player ?: return
        val frame = p.update(deltaMs)
        if (decodePending || frame == lastRequestedFrame) return
        lastRequestedFrame = frame
        decodePending = true
        val requestGeneration = generation
        WilNativeHelper.decodeFrameAsync(g.libFileName, frame) { bitmap: Bitmap? ->
            if (requestGeneration == generation && group === g) {
                image.setImageBitmap(bitmap)
                // Keep the completed frame id: the animation may remain on this
                // frame for several render ticks. Clearing it here caused the
                // same frame to be requested repeatedly until the next frame.
                decodePending = false
            }
        }
    }
}
