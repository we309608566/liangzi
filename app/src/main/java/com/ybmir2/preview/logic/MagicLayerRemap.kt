package com.ybmir2.preview.logic

/**
 * Original layer number -> this previewer's internal painter sort key.
 * Keep empty until original-client draw-order evidence or reproducible
 * real-asset comparisons establish the mapping. Never guess values.
 */
object MagicLayerRemap {
    // 后期拿到证据之后填入映射，现在是空。
    val originalToInternal: MutableMap<Int, Int> = mutableMapOf()
    fun toInternal(originalLayer: Int): Int = originalToInternal[originalLayer] ?: originalLayer
}
