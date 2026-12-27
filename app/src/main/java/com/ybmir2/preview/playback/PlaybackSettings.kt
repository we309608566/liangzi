package com.ybmir2.preview.playback

data class PlaybackSettings(
    val speed: Float = 1f,
    val loopCurrentGroup: Boolean = true,
    val autoNextGroup: Boolean = false
) {
    init { require(speed in 0.25f..4f) }
}
