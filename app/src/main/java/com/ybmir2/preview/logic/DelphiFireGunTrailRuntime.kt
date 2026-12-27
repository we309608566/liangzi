package com.ybmir2.preview.logic

import kotlin.math.abs

/**
 * Source-faithful six-node trail state for Delphi TFireGunEffect.
 *
 * This is a pure runtime primitive. The scene owner must supply the current
 * screen position and map-cell distance from the caster after its Shift step.
 */
data class DelphiFireGunNode(val x: Int = 0, val y: Int = 0, val fireNumber: Int = 0)

data class DelphiFireGunTrailSnapshot(
    val nodes: List<DelphiFireGunNode>,
    val outOfOil: Boolean,
    val finished: Boolean
)

class DelphiFireGunTrailRuntime(
    private val createdAtMs: Long,
    private val frameTimeMs: Int = 50,
    private val emissionDurationMs: Long = 800,
    private val nodeCount: Int = 6
) {
    private var lastStepMs = createdAtMs
    private val fireNodes = MutableList(nodeCount) { DelphiFireGunNode() }

    var outOfOil: Boolean = false
        private set
    var finished: Boolean = false
        private set

    init {
        require(frameTimeMs > 0)
        require(emissionDurationMs >= 0)
        require(nodeCount == 6) { "The Delphi source defines FIREGUNFRAME = 6." }
    }

    /** Mirrors TFireGunEffect.Run; timing uses Delphi strict greater-than. */
    fun tick(
        nowMs: Long,
        currentRx: Int,
        currentRy: Int,
        casterRx: Int,
        casterRy: Int,
        flyX: Int,
        flyY: Int
    ): DelphiFireGunTrailSnapshot {
        if (finished) return snapshot()
        if (nowMs - lastStepMs <= frameTimeMs) return snapshot()

        lastStepMs = nowMs
        if (!outOfOil) {
            if (abs(currentRx - casterRx) >= 5 ||
                abs(currentRy - casterRy) >= 5 ||
                nowMs - createdAtMs > emissionDurationMs
            ) {
                outOfOil = true
            }

            // The stop-triggering call still emits one last node in Delphi.
            for (i in nodeCount - 2 downTo 0) {
                val aged = fireNodes[i].copy(fireNumber = fireNodes[i].fireNumber + 1)
                fireNodes[i] = aged
                fireNodes[i + 1] = aged
            }
            fireNodes[0] = DelphiFireGunNode(x = flyX, y = flyY, fireNumber = 1)
        } else {
            var allGone = true
            for (i in nodeCount - 2 downTo 0) {
                if (fireNodes[i].fireNumber <= nodeCount) {
                    val aged = fireNodes[i].copy(fireNumber = fireNodes[i].fireNumber + 1)
                    fireNodes[i] = aged
                    fireNodes[i + 1] = aged
                    allGone = false
                }
            }
            if (allGone) finished = true
        }
        return snapshot()
    }

    fun snapshot() = DelphiFireGunTrailSnapshot(fireNodes.toList(), outOfOil, finished)

    /** Sprite frame is FireNumber - 1; zero and values above six are invisible. */
    fun visibleNodes(): List<Pair<DelphiFireGunNode, Int>> =
        fireNodes.filter { it.fireNumber in 1..nodeCount }.map { it to (it.fireNumber - 1) }
}
