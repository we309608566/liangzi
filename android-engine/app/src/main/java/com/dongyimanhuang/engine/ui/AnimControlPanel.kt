package com.dongyimanhuang.engine.ui

import android.view.View
import android.widget.AdapterView
import android.widget.Button
import android.widget.Spinner
import android.widget.Switch
import com.dongyimanhuang.engine.R
import com.dongyimanhuang.engine.anim.AnimBatchManager

class AnimControlPanel(
    root: View,
    private val batches: AnimBatchManager,
    private val grid: AnimGridAdapter,
    private val onRefresh: () -> Unit
) {
    private val prev: Button = root.findViewById(R.id.btn_prev)
    private val next: Button = root.findViewById(R.id.btn_next)
    private val auto: Switch = root.findViewById(R.id.sw_auto)
    private val speed: Spinner = root.findViewById(R.id.sp_speed)
    var autoEnabled = false
        private set
    var currentSpeed = 1f
        private set
    private var autoElapsed = 0L

    init {
        prev.setOnClickListener { if (batches.goPrevPage()) onRefresh() }
        next.setOnClickListener { if (batches.goNextPage()) onRefresh() }
        auto.setOnCheckedChangeListener { _, checked -> autoEnabled = checked; autoElapsed = 0L }
        speed.setSelection(1)
        speed.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                currentSpeed = floatArrayOf(0.5f, 1f, 2f, 3f, 5f).getOrElse(position) { 1f }
                grid.setAllSpeed(currentSpeed)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    fun tickAutoSwitch(deltaMs: Long) {
        if (!autoEnabled) return
        autoElapsed += deltaMs.coerceAtLeast(0L)
        if (autoElapsed >= 2000L) {
            autoElapsed %= 2000L
            if (batches.goNextPageAuto()) onRefresh()
        }
    }
}
