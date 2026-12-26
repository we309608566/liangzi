package com.dongyimanhuang.engine.render

import android.util.Log
import com.dongyimanhuang.engine.anim.AnimGroup
import com.dongyimanhuang.engine.anim.AnimPlayer
import com.dongyimanhuang.engine.wil.WilNativeHelper

/** One independent timeline and anchor per rendered entity/effect. */
class EntityRenderer(
    val group: AnimGroup,
    private val onFrame: (CharacterFrame?) -> Unit
) {
    val player = AnimPlayer(group)
    private var generation = 0
    private var lastRequested = -1
    private var currentIndex = -1
    private var decodePending = false
    private var rangeChecked = false
    private var rangeValid = false

    fun setSpeed(speed: Float) { player.speed = speed }
    fun setPlaying(playing: Boolean) { player.setPlaying(playing) }

    fun reset() {
        generation++
        player.reset()
        lastRequested = -1
        currentIndex = -1
        decodePending = false
        rangeChecked = false
        rangeValid = false
        onFrame(null)
    }

    private fun validateRange(): Boolean {
        if (rangeChecked) return rangeValid
        rangeChecked = true
        val total = WilNativeHelper.count(group.libFileName)
        val endExclusive = group.startFrameIndex.toLong() + group.frameCount.toLong()
        rangeValid = total > 0 && group.startFrameIndex >= 0 && endExclusive <= total.toLong()
        if (!rangeValid) {
            Log.e(TAG, "AnimGroup range invalid: lib=${group.libFileName}, start=${group.startFrameIndex}, " +
                "frames=${group.frameCount}, total=${total}, title=${group.groupTitle}")
        }
        return rangeValid
    }

    fun tick(deltaMs: Long) {
        if (!validateRange()) {
            onFrame(null)
            return
        }
        val index = player.update(deltaMs)
        currentIndex = index
        if (decodePending || index == lastRequested) return
        lastRequested = index

        val info = WilNativeHelper.loadIndexInfo(group.libFileName)[index]
        if (info == null) {
            Log.w(TAG, "Sprite metadata missing: ${group.libFileName}@$index (${group.groupTitle})")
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
                Log.w(TAG, "Sprite decode empty: ${group.libFileName}@$index (${group.groupTitle})")
                onFrame(null)
            } else {
                onFrame(CharacterFrame(bitmap, info.px, info.py))
            }
        }
    }

    companion object { private const val TAG = "MirEntity" }
}
