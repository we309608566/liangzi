package com.ybmir2.preview.playback

import com.ybmir2.preview.engine.scheduler.PreviewAction

/** Resolves one (appearance, semantic action, direction) row without deriving frame ranges. */
class MirActionResolver(private val table: MirActionTable) {
    fun findEntry(key: MirActionLookupKey): MirActionTableEntry? = table.find(key)

    fun resolve(key: MirActionLookupKey, wilFrameCount: Int): Resolution {
        if (key.appr < 0 || key.direction < 0) return Resolution.Blocked("动作查表键非法")
        if (wilFrameCount <= 0) return Resolution.Blocked("WIL 帧总数无效")
        val entry = table.find(key) ?: return Resolution.Blocked("动作表未提供条目：$key")
        if (!entry.evidence.verified) return Resolution.Blocked("动作表证据尚未核验：$key")
        if (entry.evidence.sourcePath.isBlank() || entry.evidence.locator.isBlank() ||
            !SHA256.matches(entry.evidence.sha256)) {
            return Resolution.Blocked("动作表证据引用不完整：$key")
        }
        if (entry.wilName.isBlank()) return Resolution.Blocked("动作条目未指定 WIL：$key")
        if (entry.frameIndices.isEmpty() || entry.frameIndices.any { it !in 0 until wilFrameCount }) {
            return Resolution.Blocked("动作帧索引为空或越界：$key，WIL 共 $wilFrameCount 帧")
        }
        if (entry.tickMs <= 0 || entry.blendMode !in 0..1) {
            return Resolution.Blocked("动作条目参数非法：$key")
        }
        val spec = runCatching {
            MirActionSpec(entry.frameIndices, entry.tickMs, entry.loop)
        }.getOrElse { return Resolution.Blocked("动作规格构造失败：$key：${it.message}") }
        return Resolution.Resolved(
            ResolvedMirAction(key, entry.wilName, spec, entry.blendMode, entry.layer,
                entry.hotspotOffsetX, entry.hotspotOffsetY, entry.evidence)
        )
    }

    sealed interface Resolution {
        data class Resolved(val action: ResolvedMirAction) : Resolution
        data class Blocked(val reason: String) : Resolution
    }

    companion object { private val SHA256 = Regex("^[a-fA-F0-9]{64}$") }
}

data class MirActionLookupKey(val appr: Int, val actionType: PreviewAction, val direction: Int)

fun interface MirActionTable { fun find(key: MirActionLookupKey): MirActionTableEntry? }

data class MirActionTableEntry(
    val wilName: String,
    val frameIndices: List<Int>,
    val tickMs: Int,
    val loop: Boolean,
    val blendMode: Int,
    val layer: Int,
    val hotspotOffsetX: Int,
    val hotspotOffsetY: Int,
    val evidence: ActionTableEvidence
)

data class ActionTableEvidence(
    val sourcePath: String,
    val sha256: String,
    val locator: String,
    val verified: Boolean
)

data class ResolvedMirAction(
    val key: MirActionLookupKey,
    val wilName: String,
    val spec: MirActionSpec,
    val blendMode: Int,
    val layer: Int,
    val hotspotOffsetX: Int,
    val hotspotOffsetY: Int,
    val evidence: ActionTableEvidence
)
