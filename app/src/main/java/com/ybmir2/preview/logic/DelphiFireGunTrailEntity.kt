package com.ybmir2.preview.logic

/**
 * Scene-owned moving fire-gun trail.
 *
 * Coordinates are supplied by the gameplay/preview owner each frame:
 * Rx/Ry are map cells; FlyX/FlyY are screen-space trail insertion coordinates.
 */
class DelphiFireGunTrailEntity internal constructor(
    val id: Long,
    createdAtMs: Long,
    val assetKey: String,
    val effectBase: Int,
    val layer: Int,
    currentRx: Int,
    currentRy: Int,
    casterRx: Int,
    casterRy: Int,
    flyX: Int,
    flyY: Int,
    cameraShiftX: Int,
    cameraShiftY: Int
) {
    private val runtime = DelphiFireGunTrailRuntime(createdAtMs)
    private var currentRx = currentRx
    private var currentRy = currentRy
    private var casterRx = casterRx
    private var casterRy = casterRy
    private var flyX = flyX
    private var flyY = flyY
    private var cameraShiftX = cameraShiftX
    private var cameraShiftY = cameraShiftY

    val finished: Boolean get() = runtime.finished

    @Synchronized
    fun updatePosition(
        currentRx: Int,
        currentRy: Int,
        casterRx: Int,
        casterRy: Int,
        flyX: Int,
        flyY: Int,
        cameraShiftX: Int? = null,
        cameraShiftY: Int? = null
    ) {
        this.currentRx = currentRx
        this.currentRy = currentRy
        this.casterRx = casterRx
        this.casterRy = casterRy
        this.flyX = flyX
        this.flyY = flyY
        cameraShiftX?.let { this.cameraShiftX = it }
        cameraShiftY?.let { this.cameraShiftY = it }
    }

    @Synchronized
    fun tick(nowMs: Long): DelphiFireGunTrailSnapshot = runtime.tick(
        nowMs = nowMs,
        currentRx = currentRx,
        currentRy = currentRy,
        casterRx = casterRx,
        casterRy = casterRy,
        flyX = flyX,
        flyY = flyY
    )

    @Synchronized
    fun drawCommands(): List<MagicDrawCmd> = DelphiFireGunDrawList.build(
        snapshot = runtime.snapshot(),
        assetKey = assetKey,
        effectBase = effectBase,
        layer = layer,
        cameraShiftX = cameraShiftX,
        cameraShiftY = cameraShiftY
    )
}

/** Lifecycle registry for dynamic Delphi fire-gun effects. */
object DelphiFireGunTrailManager {
    private val entities = mutableListOf<DelphiFireGunTrailEntity>()
    private var nextId = 1L

    @Synchronized
    fun create(
        createdAtMs: Long,
        currentRx: Int,
        currentRy: Int,
        casterRx: Int,
        casterRy: Int,
        flyX: Int,
        flyY: Int,
        assetKey: String = "Magic",
        effectBase: Int = 930,
        layer: Int = 0,
        cameraShiftX: Int = 0,
        cameraShiftY: Int = 0
    ): DelphiFireGunTrailEntity {
        return DelphiFireGunTrailEntity(
            id = nextId++,
            createdAtMs = createdAtMs,
            assetKey = assetKey,
            effectBase = effectBase,
            layer = layer,
            currentRx = currentRx,
            currentRy = currentRy,
            casterRx = casterRx,
            casterRy = casterRy,
            flyX = flyX,
            flyY = flyY,
            cameraShiftX = cameraShiftX,
            cameraShiftY = cameraShiftY
        ).also { entities += it }
    }

    @Synchronized
    fun updatePosition(
        id: Long,
        currentRx: Int,
        currentRy: Int,
        casterRx: Int,
        casterRy: Int,
        flyX: Int,
        flyY: Int,
        cameraShiftX: Int? = null,
        cameraShiftY: Int? = null
    ): Boolean {
        val entity = entities.firstOrNull { it.id == id } ?: return false
        entity.updatePosition(currentRx, currentRy, casterRx, casterRy, flyX, flyY, cameraShiftX, cameraShiftY)
        return true
    }

    @Synchronized
    fun tick(nowMs: Long) {
        entities.forEach { it.tick(nowMs) }
        entities.removeAll { it.finished }
    }

    @Synchronized
    fun getRenderCommands(): List<MagicDrawCmd> = entities.flatMap { it.drawCommands() }

    @Synchronized
    fun hasActiveEntities(): Boolean = entities.isNotEmpty()

    @Synchronized
    fun size(): Int = entities.size

    @Synchronized
    fun clear() {
        entities.clear()
        nextId = 1L
    }
}
