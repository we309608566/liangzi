package com.dongyimanhuang.engine.ui

import android.content.Context
import android.util.TypedValue
import android.widget.GridLayout
import com.dongyimanhuang.engine.anim.AnimGroup

class EntityPreviewAdapter(
    private val context: Context,
    private val grid: GridLayout
) {
    private val items = mutableListOf<EntityPreviewItemView>()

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

    fun tickAll(deltaMs: Long) { items.forEach { it.tick(deltaMs) } }
    fun setSpeedAll(speed: Float) { items.forEach { it.setSpeed(speed) } }

    fun clear() {
        items.forEach { it.unbind() }
        items.clear()
        grid.removeAllViews()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), context.resources.displayMetrics).toInt()
}
