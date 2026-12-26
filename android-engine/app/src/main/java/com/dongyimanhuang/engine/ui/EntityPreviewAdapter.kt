package com.dongyimanhuang.engine.ui

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.widget.GridLayout
import com.dongyimanhuang.engine.anim.AnimGroup

class EntityPreviewAdapter(private val context: Context, private val grid: GridLayout) {
    companion object { const val PAGE_SIZE = 16 }
    private val items = mutableListOf<EntityPreviewItemView>()
    private var groups: List<AnimGroup> = emptyList()
    private var page = 0
    private var speed = 1f
    private var playing = true
    val pageCount get() = ((groups.size + PAGE_SIZE - 1) / PAGE_SIZE).coerceAtLeast(1)
    val currentPage get() = page
    val itemCount get() = groups.size

    fun bindData(data: List<AnimGroup>, initialSpeed: Float) {
        groups = data.toList(); page = 0; speed = initialSpeed; showPage(0)
    }
    fun showPage(requested: Int) {
        page = requested.coerceIn(0, pageCount - 1)
        clearViews()
        grid.columnCount = 4
        repeat(PAGE_SIZE) { slot ->
            val index = page * PAGE_SIZE + slot
            val params = GridLayout.LayoutParams(GridLayout.spec(slot / 4, 1), GridLayout.spec(slot % 4, 1f)).apply {
                width = 0; height = dp(116); setMargins(dp(2), dp(2), dp(2), dp(2))
            }
            if (index < groups.size) {
                val item = EntityPreviewItemView(context)
                item.bind(groups[index], speed); item.setPlaying(playing)
                items += item; grid.addView(item, params)
            } else grid.addView(View(context).apply { setBackgroundColor(0xff171916.toInt()) }, params)
        }
    }
    fun nextPage(): Boolean { if (page + 1 >= pageCount) return false; showPage(page + 1); return true }
    fun previousPage(): Boolean { if (page == 0) return false; showPage(page - 1); return true }
    fun tickAll(deltaMs: Long) { if (playing) items.forEach { it.tick(deltaMs) } }
    fun setSpeedAll(value: Float) { speed = value; items.forEach { it.setSpeed(value) } }
    fun setPlayingAll(value: Boolean) { playing = value; items.forEach { it.setPlaying(value) } }
    fun clear() { clearViews(); groups = emptyList(); page = 0 }
    private fun clearViews() { items.forEach { it.unbind() }; items.clear(); grid.removeAllViews() }
    private fun dp(value: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), context.resources.displayMetrics).toInt()
}
