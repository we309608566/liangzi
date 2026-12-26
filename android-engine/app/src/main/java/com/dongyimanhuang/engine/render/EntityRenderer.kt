package com.dongyimanhuang.engine.render

import android.util.Log
import com.dongyimanhuang.engine.anim.AnimGroup
import com.dongyimanhuang.engine.anim.AnimPlayer
import com.dongyimanhuang.engine.wil.WilNativeHelper

/**
 * One independent timeline and anchor per rendered entity/effect.
 * All decoding still goes through WilNativeHelper -> the existing JNI decoder.
 */
class EntityRenderer(
    val group: AnimGroup,
    private val onFrame: (CharacterFrame?) -> Unit
) {
    val player = AnimPlayer(group)
    private var generation = 0
    private var lastRequested = -1
    private var currentIndex = -1
    private var decodePending = false

    fun setSpeed(speed: Float) { player.speed = speed }
    fun setPlaying(playing: Boolean) { player.setPlaying(playing) }

    fun reset() {
        generation++
        player.reset()
        lastRequested = -1
        currentIndex = -1
        decodePending = false
        onFrame(null)
    }

    fun tick(deltaMs: Long) {
        val index = player.update(deltaMs)
        currentIndex = index
        if (decodePending || index == lastRequested) return
        lastRequested = index

        val info = WilNativeHelper.loadIndexInfo(group.libFileName)[index]
        if (info == null) {
            Log.w(TAG, "missing frame metadata ${group.libFileName}@$index (${group.groupTitle})")
            onFrame(null)
            return
        }

        decodePending = true
        val requestGeneration = generation
        WilNativeHelper.decodeFrameAsync(group.libFileName, index) { bitmap ->
            if (requestGeneration != generation) return@decodeFrameAsync
            decodePending = false
            if (index != currentIndex) return@decodeFrameAsync
            if (bitmap == null) {
                Log.w(TAG, "decode returned blank ${group.libFileName}@$index (${group.groupTitle})")
                onFrame(null)
            } else {
                onFrame(CharacterFrame(bitmap, info.px, info.py))
            }
        }
    }

    companion object { private const val TAG = "MirEntity" }
}
