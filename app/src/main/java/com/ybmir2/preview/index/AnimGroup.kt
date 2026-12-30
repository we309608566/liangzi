package com.ybmir2.preview.index

data class AnimGroup(
    val name: String,
    val type: String,
    val wilName: String,
    val startRawIndex: Int,
    val frameCount: Int,
    val loop: Boolean,
    val blendMode: String,
    val comment: String,
    val frameDelayMs: Int? = null,
    val skip: Int? = null,
    val directionCount: Int? = null
)
