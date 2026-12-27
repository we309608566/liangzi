package com.ybmir2.preview.logic

import com.ybmir2.preview.jni.NativeSpriteBridge

object HumActorSceneRenderer {
    // Delphi Grobal2.pas: UNITX=48, UNITY=32, HALFX=24, HALFY=16.
    // Static-source anchor formula only; final visual alignment remains pending real-device asset comparison.
    private const val MAGIC_HALF_UNIT_X = 24f
    private const val MAGIC_HALF_UNIT_Y = 16f

    internal data class FrameKey(val libraryId: Int, val frameIndex: Int)

    internal fun nextPinnedMagicFrames(
        previous: Set<FrameKey>,
        requested: Set<FrameKey>,
        loaded: Set<FrameKey>
    ): Set<FrameKey> = previous.intersect(requested) + loaded
    internal data class ResolvedMagicDrawCommand(val drawCommand: MagicDrawCmd, val libraryId: Int)
    private data class PendingMagic(val command: MagicDrawCmd, val libraryId: Int, val key: FrameKey)

    @Volatile
    var lastMagicRenderWarning: String? = null
        private set

    private var pinnedFrames: Set<FrameKey> = emptySet()
    private var pinnedMagicFrames: Set<FrameKey> = emptySet()

    fun invalidate() {
        pinnedFrames = emptySet()
        pinnedMagicFrames = emptySet()
    }

    fun canRender(scene: HumActorSceneBuilder.Result): Boolean =
        scene.parts.any { it.layer == HumLayerComposition.Layer.BODY }

    /** Collect independent Magic instances; lifecycle manager does not sort them. */
    fun collectMagicDrawList(): List<MagicDrawCmd> =
        (
            MagicEntityManager.getRenderList().map { entity ->
                MagicDrawCmd(
                    assetKey = entity.def.wilAssetKey,
                    spriteIndex = entity.getCurrentSpriteIndex(),
                    drawX = entity.x,
                    drawY = entity.y,
                    layer = entity.def.layer
                )
            } + DelphiFireGunTrailManager.getRenderCommands()
        ).sortedWith(compareBy<MagicDrawCmd> { it.layer }.thenBy { it.drawY }.thenBy { it.drawX })

    private fun releaseFrames(frames: Set<FrameKey>) {
        for ((libraryId, entries) in frames.groupBy { it.libraryId }) {
            NativeSpriteBridge.nativeReleaseLibraryFrames(
                libraryId, entries.map { it.frameIndex }.toIntArray()
            )
        }
    }

    private fun prepareMagicFrames(commands: List<MagicDrawCmd>): List<ResolvedMagicDrawCommand> {
        val unresolved = commands.firstOrNull {
            HumLibraryRegistry.resolveMagicAssetKey(it.assetKey) == null
        }
        val invalidFrame = commands.firstOrNull {
            HumLibraryRegistry.magicFrameIssue(it.assetKey, it.spriteIndex) != null
        }
        val resolved = commands.mapNotNull { command ->
            if (HumLibraryRegistry.magicFrameIssue(command.assetKey, command.spriteIndex) != null) {
                return@mapNotNull null
            }
            val libraryId = HumLibraryRegistry.resolveMagicAssetKey(command.assetKey) ?: return@mapNotNull null
            PendingMagic(command, libraryId, FrameKey(libraryId, command.spriteIndex))
        }
        val requested = resolved.mapTo(linkedSetOf()) { it.key }
        val toLoad = requested - pinnedMagicFrames
        val loaded = linkedSetOf<FrameKey>()
        var preloadFailure: PendingMagic? = null
        for ((libraryId, entries) in toLoad.groupBy { it.libraryId }) {
            if (NativeSpriteBridge.nativePreloadLibraryFrames(
                    libraryId, entries.map { it.frameIndex }.toIntArray()
                )
            ) {
                loaded.addAll(entries)
            } else if (preloadFailure == null) {
                preloadFailure = resolved.firstOrNull { it.key in entries }
            }
        }
        val nextPinned = nextPinnedMagicFrames(pinnedMagicFrames, requested, loaded)
        releaseFrames(pinnedMagicFrames - nextPinned)
        pinnedMagicFrames = nextPinned
        lastMagicRenderWarning = when {
            commands.isEmpty() -> null
            unresolved != null -> "技能图库未解析：" + unresolved.assetKey + "；请确认对应 WIL/WIX 已打开"
            invalidFrame != null -> HumLibraryRegistry.magicFrameIssue(
                invalidFrame.assetKey, invalidFrame.spriteIndex
            )
            preloadFailure != null -> "技能帧预加载失败：${preloadFailure.command.assetKey}，帧 ${preloadFailure.command.spriteIndex}"
            resolved.isEmpty() -> "没有可渲染的技能图库"
            else -> null
        }
        return resolved.filter { it.key in pinnedMagicFrames }
            .map { ResolvedMagicDrawCommand(it.command, it.libraryId) }
    }

    internal data class CombinedDrawCommand(
        val libraryId: Int,
        val spriteIndex: Int,
        val offsetX: Float,
        val offsetY: Float,
        val layerOrder: Int,
        val sortY: Float
    )

    /** Merge Hum part commands and independent Magic commands into one layer/Y painter list. */
    internal fun buildCombinedDrawList(
        actorParts: List<HumActorSceneBuilder.Part>,
        magicCommands: List<ResolvedMagicDrawCommand>,
        anchorX: Float,
        anchorY: Float
    ): List<CombinedDrawCommand> {
        val combined = mutableListOf<CombinedDrawCommand>()
        actorParts.forEach { part ->
            combined += CombinedDrawCommand(
                libraryId = part.libraryId,
                spriteIndex = part.frameIndex,
                offsetX = 0f,
                offsetY = 0f,
                layerOrder = part.layer.ordinal,
                sortY = anchorY
            )
        }
        magicCommands.forEach { resolved ->
            val command = resolved.drawCommand
            combined += CombinedDrawCommand(
                libraryId = resolved.libraryId,
                spriteIndex = command.spriteIndex,
                offsetX = command.drawX - anchorX - MAGIC_HALF_UNIT_X,
                offsetY = command.drawY - anchorY - MAGIC_HALF_UNIT_Y,
                // 内部排序 key，待原版源码/素材测试确认语义；当前不应用未经证实的原版映射。
                layerOrder = command.layer,
                sortY = command.drawY.toFloat()
            )
        }
        return combined.sortedWith(
            compareBy<CombinedDrawCommand> { it.layerOrder }.thenBy { it.sortY }
        )
    }

    private fun submitCombined(
        commands: List<CombinedDrawCommand>,
        anchorX: Float,
        anchorY: Float
    ): Boolean {
        if (commands.isEmpty()) return false
        return NativeSpriteBridge.nativeRenderCombinedScene(
            libraryIds = commands.map { it.libraryId }.toIntArray(),
            frameIndices = commands.map { it.spriteIndex }.toIntArray(),
            offsetsXY = FloatArray(commands.size * 2) { index ->
                val command = commands[index / 2]
                if (index % 2 == 0) command.offsetX else command.offsetY
            },
            layerOrders = commands.map { it.layerOrder }.toIntArray(),
            sortYs = commands.map { it.sortY }.toFloatArray(),
            anchorX = anchorX,
            anchorY = anchorY
        )
    }

    fun render(
        scene: HumActorSceneBuilder.Result,
        anchorX: Float,
        anchorY: Float
    ): Boolean {
        if (!canRender(scene)) {
            releaseFrames(pinnedFrames)
            pinnedFrames = emptySet()
            releaseFrames(pinnedMagicFrames)
            pinnedMagicFrames = emptySet()
            return false
        }

        val actorRequested = scene.parts.mapTo(linkedSetOf()) {
            FrameKey(it.libraryId, it.frameIndex)
        }
        val actorToLoad = actorRequested - pinnedFrames
        val actorLoaded = linkedSetOf<FrameKey>()
        for ((libraryId, entries) in actorToLoad.groupBy { it.libraryId }) {
            if (NativeSpriteBridge.nativePreloadLibraryFrames(
                    libraryId, entries.map { it.frameIndex }.toIntArray()
                )
            ) actorLoaded.addAll(entries)
        }
        val nextActorPinned = pinnedFrames.intersect(actorRequested) + actorLoaded
        releaseFrames(pinnedFrames - nextActorPinned)
        pinnedFrames = nextActorPinned

        val magic = prepareMagicFrames(collectMagicDrawList())
        val combined = buildCombinedDrawList(
            scene.parts,
            magic,
            anchorX,
            anchorY
        )
        return submitCombined(combined, anchorX, anchorY)
    }

    /** Draw Magic entities on an otherwise empty preview canvas. */
    fun renderMagicOnly(anchorX: Float, anchorY: Float) {
        NativeSpriteBridge.nativeClear()
        val magic = prepareMagicFrames(collectMagicDrawList())
        val combined = buildCombinedDrawList(
            emptyList(),
            magic,
            anchorX,
            anchorY
        )
        submitCombined(combined, anchorX, anchorY)
    }
}
