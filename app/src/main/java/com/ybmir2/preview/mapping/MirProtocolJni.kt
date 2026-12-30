package com.ybmir2.preview.mapping

import com.ybmir2.preview.index.ProtoAnimResult

/** Encodes and parses an in-process preview protocol message; no socket or server is used. */
object MirProtocolJni {
    init { System.loadLibrary("ybmir2native") }

    private external fun nativeParseMappedPacket(
        kind: Int,
        id: Int,
        wilName: String,
        startFrame: Int,
        frameCount: Int,
        blendMode: Int,
        loop: Boolean,
        delayMs: Int
    ): String?

    fun feedMonster(appr: Int, rule: FrameGroupRule): ProtoAnimResult? =
        ProtoAnimResult.parseNative(nativeParseMappedPacket(0, appr, rule.wil, rule.startFrame,
            rule.frameCount, rule.blendMode, rule.loop, rule.delayMs))

    fun feedMagic(effectId: Int, rule: FrameGroupRule): ProtoAnimResult? =
        ProtoAnimResult.parseNative(nativeParseMappedPacket(1, effectId, rule.wil, rule.startFrame,
            rule.frameCount, rule.blendMode, rule.loop, rule.delayMs))
}
