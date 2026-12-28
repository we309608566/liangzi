package com.ybmir2.preview.ui
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.SurfaceHolder
import android.view.SurfaceView
/** Placeholder SurfaceView; full Mir2 rendering is intentionally deferred. */
class PreviewRenderer @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
 SurfaceView(context, attrs), SurfaceHolder.Callback {
 private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
 init { holder.addCallback(this); setBackgroundColor(Color.rgb(24, 22, 20)) }
 override fun surfaceCreated(holder: SurfaceHolder) = drawPlaceholder(holder)
 override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = drawPlaceholder(holder)
 override fun surfaceDestroyed(holder: SurfaceHolder) = Unit
 private fun drawPlaceholder(h: SurfaceHolder) {
  val c: Canvas = h.lockCanvas() ?: return
  try {
   c.drawColor(Color.rgb(24, 22, 20))
   paint.color = Color.rgb(190, 165, 112); paint.textSize = 22f
   c.drawText("ybmir2-preview 1.0 - WIL parser stub", 24f, 42f, paint)
   paint.color = Color.LTGRAY; paint.textSize = 14f
   c.drawText("Build baseline ready; sprite decoding is disabled.", 24f, 68f, paint)
  } finally { h.unlockCanvasAndPost(c) }
 }
}
