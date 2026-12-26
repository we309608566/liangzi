package com.dongyimanhuang.engine.ui

import android.content.Context
import android.view.View
import android.widget.GridLayout
import com.dongyimanhuang.engine.anim.AnimBatchManager
import com.dongyimanhuang.engine.anim.AnimGroup

class AnimGridAdapter(context: Context, private val grid: GridLayout) {
    private val itemViews = mutableListOf<AnimGridItemView>()
    private val blankViews = mutableListOf<View>()
    private val ctx = context

    fun bindBatch(batch: List<AnimGroup>, speed: Float) {
        itemViews.forEach { it.unbind() }
        grid.removeAllViews()
        itemViews.clear()
        blankViews.clear()
        grid.columnCount = 4
        grid.rowCount = 4
        repeat(AnimBatchManager.PAGE_SIZE) { index ->
            val item = AnimGridItemView(ctx)
            if (index < batch.size) {
                item.bind(batch[index], speed)
                itemViews.add(item)
            } else blankViews.add(item)
            val row = index / 4
            val col = index % 4
            val params = GridLayout.LayoutParams(
                GridLayout.spec(row, 1, 1f),
                GridLayout.spec(col, 1, 1f)
            ).apply {
                width = 0
                height = 0
                setMargins(2, 2, 2, 2)
            }
            grid.addView(item, params)
        }
    }

    fun tickAll(deltaMs: Long) { itemViews.forEach { it.tick(deltaMs) } }
    fun setAllSpeed(speed: Float) { itemViews.forEach { it.setSpeed(speed) } }
    fun resetAllAnimation() { itemViews.forEach { it.resetAnimation() } }
    fun clear() { itemViews.forEach { it.unbind() }; itemViews.clear(); grid.removeAllViews() }
}
