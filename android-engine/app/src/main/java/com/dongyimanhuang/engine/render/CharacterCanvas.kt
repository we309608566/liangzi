package com.dongyimanhuang.engine.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

data class CharacterFrame(val bitmap:Bitmap,val px:Int,val py:Int)

class CharacterCanvas {
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG)
    var body:CharacterFrame?=null
    var equipment:CharacterFrame?=null
    var skill:CharacterFrame?=null
    fun draw(canvas:Canvas,baseX:Float,baseY:Float) {
        canvas.drawColor(Color.rgb(16,18,16))
        drawSlot(canvas,body,baseX,baseY)
        drawSlot(canvas,equipment,baseX,baseY)
        drawSlot(canvas,skill,baseX,baseY)
    }
    private fun drawSlot(canvas:Canvas,frame:CharacterFrame?,baseX:Float,baseY:Float) {
        if(frame==null||frame.bitmap.isRecycled)return
        canvas.drawBitmap(frame.bitmap,baseX-frame.px,baseY-frame.py,paint)
    }
}
