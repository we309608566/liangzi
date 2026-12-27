package com.ybmir2.preview.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import java.util.IdentityHashMap

/**
 * Multi-layer scene canvas.
 *
 * Scene coordinates and painter order are explicit inputs. No tile size, layer
 * mapping, animation grouping, or original-client ordering is guessed here.
 */
class MirSceneView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var layers: List<SceneLayer<Bitmap>> = emptyList()
    private var cameraX = 0f
    private var cameraY = 0f
    private var zoom = 1f
    private var frameIndex = -1

    /** Compatibility entry point for the current single-frame inspection screen. */
    fun showFrame(bitmap: Bitmap, anchorX: Int, anchorY: Int, index: Int) {
        showLayers(
            listOf(SceneLayer("frame-$index", bitmap, 0f, 0f,
                anchorX.toFloat(), anchorY.toFloat(), 0)),
            cameraX = 0f,
            cameraY = 0f,
            zoom = 1f,
            labelIndex = index
        )
    }

    /**
     * Replaces the visible scene. anchorX/anchorY are hotspot positions in the
     * common scene coordinate space; hotX/hotY are subtracted only in onDraw.
     * The caller owns the semantic meaning of zOrder and camera coordinates.
     */
    fun showLayers(
        newLayers: List<SceneLayer<Bitmap>>,
        cameraX: Float = 0f,
        cameraY: Float = 0f,
        zoom: Float = 1f,
        labelIndex: Int = -1
    ) {
        require(cameraX.isFinite() && cameraY.isFinite()) { "Camera coordinates must be finite" }
        require(zoom.isFinite() && zoom > 0f) { "Zoom must be positive and finite" }
        val retained = IdentityHashMap<Bitmap, Boolean>()
        newLayers.forEach { retained[it.content] = true }
        val oldBitmaps = IdentityHashMap<Bitmap, Boolean>()
        layers.forEach { oldBitmaps[it.content] = true }
        oldBitmaps.keys.filter { it !in retained }
            .forEach { if (!it.isRecycled) it.recycle() }
        layers = SceneComposition.ordered(newLayers)
        this.cameraX = cameraX
        this.cameraY = cameraY
        this.zoom = zoom
        frameIndex = labelIndex
        invalidate()
    }

    fun clearFrame() {
        val owned = IdentityHashMap<Bitmap, Boolean>()
        layers.forEach { owned[it.content] = true }
        owned.keys.forEach { if (!it.isRecycled) it.recycle() }
        layers = emptyList()
        frameIndex = -1
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(28, 31, 29))
        val visible = layers.filter { !it.content.isRecycled }
        if (visible.isEmpty()) {
            paint.color = Color.LTGRAY
            paint.alpha = 255
            paint.textSize = 14f
            canvas.drawText("等待选择 WIL/WIX 图库", 20f, 36f, paint)
            return
        }

        val minX = visible.minOf { it.left }
        val minY = visible.minOf { it.top }
        val maxX = visible.maxOf { it.left + it.content.width }
        val maxY = visible.maxOf { it.top + it.content.height }
        val sceneWidth = (maxX - minX).coerceAtLeast(1f)
        val sceneHeight = (maxY - minY).coerceAtLeast(1f)
        val availableWidth = (width - paddingLeft - paddingRight).coerceAtLeast(1).toFloat()
        val availableHeight = (height - paddingTop - paddingBottom).coerceAtLeast(1).toFloat()
        val fitScale = minOf(availableWidth / sceneWidth, availableHeight / sceneHeight, 4f)
        val scale = fitScale * zoom
        val centerX = width / 2f
        val centerY = height / 2f

        for (layer in visible) {
            val bitmap = layer.content
            val left = centerX + (layer.left - cameraX) * scale
            val top = centerY + (layer.top - cameraY) * scale
            paint.alpha = (layer.alpha * 255f).toInt().coerceIn(0, 255)
            canvas.drawBitmap(bitmap, null,
                RectF(left, top, left + bitmap.width * scale, top + bitmap.height * scale), paint)
        }
        paint.alpha = 255
        paint.color = Color.LTGRAY
        paint.textSize = 12f
        val label = if (frameIndex >= 0) "WIL frame #$frameIndex" else "Scene layers: ${visible.size}"
        canvas.drawText(label, 12f, height - 12f, paint)
    }
}
