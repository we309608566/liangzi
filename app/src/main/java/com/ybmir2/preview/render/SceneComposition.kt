package com.ybmir2.preview.render

/**
 * One explicitly positioned scene layer. anchorX/anchorY locate the frame hotspot
 * in scene coordinates; the renderer subtracts hotX/hotY exactly once.
 *
 * zOrder is supplied by the caller. This model deliberately does not infer
 * original-client layer semantics from WIX indices or filenames.
 */
data class SceneLayer<T>(
    val id: String,
    val content: T,
    val anchorX: Float,
    val anchorY: Float,
    val hotX: Float,
    val hotY: Float,
    val zOrder: Int,
    val alpha: Float = 1f
) {
    init {
        require(id.isNotBlank()) { "Scene layer id must not be blank" }
        require(anchorX.isFinite() && anchorY.isFinite()) { "Scene anchor must be finite" }
        require(hotX.isFinite() && hotY.isFinite()) { "Frame hotspot must be finite" }
        require(alpha.isFinite() && alpha in 0f..1f) { "Layer alpha must be between 0 and 1" }
    }

    /** Top-left position in scene coordinates after applying the hotspot once. */
    val left: Float get() = anchorX - hotX
    val top: Float get() = anchorY - hotY
}

/** Stable painter ordering: equal zOrder values retain caller insertion order. */
object SceneComposition {
    fun <T> ordered(layers: List<SceneLayer<T>>): List<SceneLayer<T>> =
        layers.sortedBy { it.zOrder }
}
