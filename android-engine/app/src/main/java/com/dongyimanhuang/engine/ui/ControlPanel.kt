package com.dongyimanhuang.engine.ui

import android.view.View
import android.widget.AdapterView
import android.widget.Spinner
import android.widget.Switch
import com.dongyimanhuang.engine.R
import com.dongyimanhuang.engine.anim.HumAction

class ControlPanel(root:View,onAction:(HumAction)->Unit,onDirection:(Int)->Unit,onSpeed:(Float)->Unit,onPlaying:(Boolean)->Unit) {
    private val speeds=floatArrayOf(0.5f,1f,2f,3f,5f)
    init {
        root.findViewById<Spinner>(R.id.sp_action).onItemSelectedListener=listener{onAction(HumAction.values()[it])}
        root.findViewById<Spinner>(R.id.sp_dir).onItemSelectedListener=listener(onDirection)
        root.findViewById<Spinner>(R.id.sp_speed).onItemSelectedListener=listener{onSpeed(speeds[it.coerceIn(speeds.indices)])}
        root.findViewById<Switch>(R.id.sw_play).setOnCheckedChangeListener{_,checked->onPlaying(checked)}
    }
    private fun listener(block:(Int)->Unit)=object:AdapterView.OnItemSelectedListener{
        override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long)=block(position)
        override fun onNothingSelected(parent:AdapterView<*>?){}
    }
}
