package com.ybmir2.preview.playback

/**
 * Resolves semantic Mir2 actions from an explicitly verified action table.
 *
 * This class deliberately has no built-in frame ranges, direction counts, timing,
 * blend modes, layers, or hotspot offsets. Missing source data is a blocked result.
 */
class MirActionResolver(
    private val table: MirActionTable
) {
    fun resolve(actionKey: String, wilFrameCount: Int): Resolution {
        if (actionKey.isBlank()) return Resolution.Blocked("动作键为空")
        if (wilFrameCount <= 0) return Resolution.Blocked("WIL 帧总数无效")

        val entry = table.find(actionKey)
            ?: return Resolution.Blocked("动作表未提供条目：$actionKey")
        if (!entry.evidence.verified) {
            return Resolution.Blocked("动作表证据尚未核验：$actionKey")
        }
        if (entry.evidence.sourcePath.isBlank() ||
            entry.evidence.locator.isBlank() ||
            !SHA256.matches(entry.evidence.sha256)
        ) {
            return Resolution.Blocked("动作表证据引用不完整：$actionKey")
        }
        if (entry.wilName.isBlank()) return Resolution.Blocked("动作条目未指定 WIL：$actionKey")
        if (entry.startRawIndex < 0 || entry.frameCount <= 0 ||
            entry.skip < 0 || entry.directionCount <= 0 ||
            entry.frameDelayMs <= 0 || entry.blendMode !in 0..1
        ) {
            return Resolution.Blocked("动作条目参数非法：$actionKey")
        }

        val stride = entry.frameCount.toLong() + entry.skip.toLong()
        val endExclusive = entry.startRawIndex.toLong() +
            entry.directionCount.toLong() * stride
        if (stride <= 0L || endExclusive > wilFrameCount.toLong()) {
            return Resolution.Blocked(
                "动作帧范围越界：$actionKey，要求 [${entry.startRawIndex}, $endExclusive)，WIL 共 $wilFrameCount 帧"
            )
        }

        val spec = runCatching {
            MirActionSpec(
                startRawIndex = entry.startRawIndex,
                frameCount = entry.frameCount,
                skip = entry.skip,
                frameDelayMs = entry.frameDelayMs,
                directionCount = entry.directionCount,
                loop = entry.loop
            )
        }.getOrElse {
            return Resolution.Blocked("动作规格构造失败：$actionKey：${it.message}")
        }

        return Resolution.Resolved(
            ResolvedMirAction(
                actionKey = actionKey,
                wilName = entry.wilName,
                spec = spec,
                blendMode = entry.blendMode,
                layer = entry.layer,
                hotspotOffsetX = entry.hotspotOffsetX,
                hotspotOffsetY = entry.hotspotOffsetY,
                evidence = entry.evidence
            )
        )
    }

    sealed interface Resolution {
        data class Resolved(val action: ResolvedMirAction) : Resolution
        data class Blocked(val reason: String) : Resolution
    }

    companion object {
        private val SHA256 = Regex("^[a-fA-F0-9]{64}$")
    }
}

/** Adapter implemented by a parser for a real, source-verified original action table. */
fun interface MirActionTable {
    fun find(actionKey: String): MirActionTableEntry?
}

data class MirActionTableEntry(
    val wilName: String,
    val startRawIndex: Int,
    val frameCount: Int,
    val skip: Int,
    val directionCount: Int,
    val frameDelayMs: Int,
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
    val actionKey: String,
    val wilName: String,
    val spec: MirActionSpec,
    val blendMode: Int,
    val layer: Int,
    val hotspotOffsetX: Int,
    val hotspotOffsetY: Int,
    val evidence: ActionTableEvidence
)
