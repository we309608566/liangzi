package com.dongyimanhuang.engine.ui

import android.content.Context
import android.util.TypedValue
import android.widget.GridLayout
import com.dongyimanhuang.engine.anim.AnimGroup
import kotlin.math.ceil

class EntityPreviewAdapter(
    private val context: Context,
    private val grid: GridLayout
) {
    private val items = mutableListOf<EntityPreviewItemView>()
    private var cursor = 0

    fun bindData(groups: List<AnimGroup>, speed: Float) {
        clear()
        grid.columnCount = 4
        groups.forEachIndexed { index, group ->
            val item = EntityPreviewItemView(context)
            item.bind(group, speed)
            items += item
            val params = GridLayout.LayoutParams(
                GridLayout.spec(index / 4, 1),
                GridLayout.spec(index % 4, 1, 1f)
            ).apply {
                width = 0
                height = dp(132)
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            grid.addView(item, params)
        }
    }

    /**
     * Spread decode requests over frames. A full Hum + monster + skill list can
     * exceed the native helper's bounded decode queue if every cell requests
     * its first frame in the same Choreographer callback.
     */
    fun tickAll(deltaMs: Long) {
        if (items.isEmpty()) return
        val batchSize = 12
        val cyclesPerRound = ceil(items.size.toDouble() / batchSize).toInt().coerceAtLeast(1)
        val scaledDelta = (deltaMs * cyclesPerRound).coerceAtMost(250L)
        repeat(batchSize.coerceAtMost(items.size)) {
            items[cursor].tick(scaledDelta)
            cursor = (cursor + 1) % items.size
        }
    }

    fun setSpeedAll(speed: Float) { items.forEach { it.setSpeed(speed) } }

    fun clear() {
        items.forEach { it.unbind() }
        items.clear()
        cursor = 0
        grid.removeAllViews()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), context.resources.displayMetrics).toInt()
}
