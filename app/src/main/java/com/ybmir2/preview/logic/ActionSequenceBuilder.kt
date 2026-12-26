package com.ybmir2.preview.logic

/**
 * Source-level action metadata used to turn configured Mir2 actions into sprite
 * sequences. This class deliberately does not parse INI text: the exact
 * Monster.ini / Magic.ini field mapping must be supplied by a verified config adapter.
 */
data class DirectionalActionDef(
    val name: String,
    val start: Int,
    val frameCount: Int,
    val skipCount: Int,
    val frameTimeMs: Int,
    val loop: Boolean,
    val usesTick: Int = 0
) {
    init {
        require(name.isNotBlank()) { "Action name must not be blank" }
        require(start >= 0) { "Action start must be non-negative" }
        require(frameCount > 0) { "Action frameCount must be positive" }
        require(skipCount >= 0) { "Action skipCount must be non-negative" }
        require(frameTimeMs > 0) { "frameTimeMs must be positive" }
        require(usesTick >= 0) { "usesTick must be non-negative" }
        require(start.toLong() + 7L * (frameCount.toLong() + skipCount) + frameCount <= Int.MAX_VALUE) {
            "Directional action frame range overflows Int"
        }
    }
}

data class MagicEffectDef(
    val name: String,
    val start: Int,
    val frameCount: Int,
    val frameTimeMs: Int,
    val loop: Boolean,
    val layer: Int = 0,
    val attachmentMode: String = "world"
) {
    init {
        require(name.isNotBlank()) { "Effect name must not be blank" }
        require(start >= 0) { "Effect start must be non-negative" }
        require(frameCount > 0) { "Effect frameCount must be positive" }
        require(frameTimeMs > 0) { "frameTimeMs must be positive" }
        require(start.toLong() + frameCount <= Int.MAX_VALUE) { "Effect frame range overflows Int" }
        require(attachmentMode.isNotBlank()) { "Effect attachmentMode must not be blank" }
    }
}

/** A semantic action sequence; indices are local to this action, not a playback cursor. */
data class BuiltActionSequence(
    val name: String,
    val spriteIndices: List<Int>,
    val frameTimeMs: Int,
    val loop: Boolean,
    val direction: Int? = null,
    val usesTick: Int = 0,
    val layer: Int? = null,
    val attachmentMode: String? = null
) {
    init {
        require(spriteIndices.isNotEmpty())
        require(frameTimeMs > 0)
        require(usesTick >= 0)
        require(spriteIndices.all { it >= 0 })
    }

    fun toPlayerGroup() = AnimPlayer.Group(
        name, spriteIndices, frameTimeMs, loop,
        usesTick = usesTick,
        direction = direction,
        layer = layer,
        attachmentMode = attachmentMode
    )
}

object ActionSequenceBuilder {
    /**
     * Mir2 eight-direction block layout:
     * base = start + direction * (frameCount + skipCount)
     * The skip belongs between direction blocks; it is not displayed.
     */
    fun directional(def: DirectionalActionDef, direction: Int): BuiltActionSequence {
        require(direction in 0..7) { "Direction must be in 0..7" }
        val base = def.start + direction * (def.frameCount + def.skipCount)
        return BuiltActionSequence(
            name = "${def.name} 方向$direction",
            spriteIndices = (base until base + def.frameCount).toList(),
            frameTimeMs = def.frameTimeMs,
            loop = def.loop,
            direction = direction,
            usesTick = def.usesTick
        )
    }

    /** Build all eight directions for one action, preserving the configured action order. */
    fun allDirections(def: DirectionalActionDef): List<BuiltActionSequence> =
        (0..7).map { direction -> directional(def, direction) }

    /** Build every supplied action in order; no fixed four-action whitelist is imposed. */
    fun allDirections(definitions: List<DirectionalActionDef>): List<BuiltActionSequence> =
        definitions.flatMap(::allDirections)

    /** Hum uses the same directional block calculation while retaining Delphi usetick metadata. */
    fun human(def: DirectionalActionDef, direction: Int): BuiltActionSequence =
        directional(def, direction)

    /** Magic/effect frames are one continuous range and are independent of actor direction. */
    fun magic(def: MagicEffectDef): BuiltActionSequence =
        BuiltActionSequence(
            name = def.name,
            spriteIndices = (def.start until def.start + def.frameCount).toList(),
            frameTimeMs = def.frameTimeMs,
            loop = def.loop,
            layer = def.layer,
            attachmentMode = def.attachmentMode
        )
}
