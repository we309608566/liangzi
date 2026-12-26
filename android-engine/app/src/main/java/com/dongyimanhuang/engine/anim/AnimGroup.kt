package com.dongyimanhuang.engine.anim

data class AnimGroup(
    val libFileName: String,
    val groupTitle: String,
    val startFrameIndex: Int,
    val frameCount: Int,
    val isLoop: Boolean
)
