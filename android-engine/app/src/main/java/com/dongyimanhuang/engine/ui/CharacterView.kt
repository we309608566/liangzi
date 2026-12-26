package com.dongyimanhuang.engine.ui

import android.content.Context
import android.graphics.Canvas
import android.util.Log
import android.util.AttributeSet
import android.view.View
import com.dongyimanhuang.engine.anim.AnimPlayer
import com.dongyimanhuang.engine.render.CharacterCanvas
import com.dongyimanhuang.engine.render.CharacterFrame
import com.dongyimanhuang.engine.wil.WilNativeHelper

class CharacterView @JvmOverloads constructor(context:Context,attrs:AttributeSet?=null):View(context,attrs) {
    private val scene=CharacterCanvas()
    private var player:AnimPlayer?=null
    private var lastRequested=-1
    private var currentIndex=-1
    private var generation=0
    private var decodePending=false

    fun bind(start:Int,count:Int,loop:Boolean,speed:Float) {
        generation++
        player=AnimPlayer(start,count,loop).apply{this.speed=speed}
        lastRequested=-1
        currentIndex=-1
        decodePending=false
        scene.body=null
        invalidate()
    }
    fun setSpeed(value:Float){player?.speed=value}
    fun setPlaying(value:Boolean){player?.setPlaying(value)}

    fun tick(deltaMs:Long) {
        val p=player?:return
        val index=p.update(deltaMs)
        currentIndex=index
        if(decodePending || index==lastRequested)return
        lastRequested=index
        val token=generation
        val info=WilNativeHelper.loadIndexInfo("Hum")[index]
        if(info==null) {
            Log.w("WilNative","missing frame metadata Hum@$index")
            scene.body=null
            invalidate()
            return
        }
        decodePending=true
        WilNativeHelper.decodeAsync("Hum",index){bitmap->
            if(token!=generation)return@decodeAsync
            decodePending=false
            if(index!=currentIndex)return@decodeAsync
            if(bitmap==null) {
                Log.w("WilNative","decode returned blank Hum@$index")
                scene.body=null
            } else scene.body=CharacterFrame(bitmap,info.px,info.py)
            invalidate()
        }
    }

    override fun onDraw(canvas:Canvas) {
        super.onDraw(canvas)
        scene.draw(canvas,width*0.5f,height*0.5f)
    }
}
