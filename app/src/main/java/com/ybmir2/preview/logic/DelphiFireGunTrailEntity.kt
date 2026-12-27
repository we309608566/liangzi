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
    casterDisplacementX: Int,
    casterDisplacementY: Int,
    casterShiftXAtCast: Int = 0,
    casterShiftYAtCast: Int = 0
) {
    private val runtime = DelphiFireGunTrailRuntime(createdAtMs)
    private val casterAnchor = DelphiFireGunCasterAnchor.capture(
        casterRx, casterRy, casterShiftXAtCast, casterShiftYAtCast
    )
    private var currentRx = currentRx
    private var currentRy = currentRy
    private var casterRx = casterRx
    private var casterRy = casterRy
    private var flyX = flyX
    private var flyY = flyY
    private var casterDisplacementX = casterDisplacementX
    private var casterDisplacementY = casterDisplacementY

    val finished: Boolean get() = runtime.finished

    @Synchronized
    fun updatePosition(
        currentRx: Int,
        currentRy: Int,
        casterRx: Int,
        casterRy: Int,
        flyX: Int,
        flyY: Int,
        casterDisplacementX: Int? = null,
        casterDisplacementY: Int? = null
    ) {
        this.currentRx = currentRx
        this.currentRy = currentRy
        this.casterRx = casterRx
        this.casterRy = casterRy
        this.flyX = flyX
        this.flyY = flyY
        casterDisplacementX?.let { this.casterDisplacementX = it }
        casterDisplacementY?.let { this.casterDisplacementY = it }
    }

    /**
     * Update the caster's real Delphi screen anchor. FireMyselfX/Y are captured
     * at cast creation; current pixel position minus that immutable anchor is
     * the displacement subtracted from every trail node while drawing.
     */
    @Synchronized
    fun updateCasterPixelPosition(
        effectRx: Int,
        effectRy: Int,
        casterRx: Int,
        casterRy: Int,
        casterShiftX: Int,
        casterShiftY: Int,
        flyX: Int,
        flyY: Int
    ) {
        this.currentRx = effectRx
        this.currentRy = effectRy
        this.casterRx = casterRx
        this.casterRy = casterRy
        this.flyX = flyX
        this.flyY = flyY
        val displacement = casterAnchor.displacement(
            casterRx, casterRy, casterShiftX, casterShiftY
        )
        this.casterDisplacementX = displacement.x
        this.casterDisplacementY = displacement.y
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
        casterDisplacementX = casterDisplacementX,
        casterDisplacementY = casterDisplacementY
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
        casterDisplacementX: Int = 0,
        casterDisplacementY: Int = 0,
        casterShiftXAtCast: Int = 0,
        casterShiftYAtCast: Int = 0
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
            casterDisplacementX = casterDisplacementX,
            casterDisplacementY = casterDisplacementY,
            casterShiftXAtCast = casterShiftXAtCast,
            casterShiftYAtCast = casterShiftYAtCast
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
        casterDisplacementX: Int? = null,
        casterDisplacementY: Int? = null
    ): Boolean {
        val entity = entities.firstOrNull { it.id == id } ?: return false
        entity.updatePosition(currentRx, currentRy, casterRx, casterRy, flyX, flyY, casterDisplacementX, casterDisplacementY)
        return true
    }

    @Synchronized
    fun updateCasterPixelPosition(
        id: Long,
        effectRx: Int,
        effectRy: Int,
        casterRx: Int,
        casterRy: Int,
        casterShiftX: Int,
        casterShiftY: Int,
        flyX: Int,
        flyY: Int
    ): Boolean {
        val entity = entities.firstOrNull { it.id == id } ?: return false
        entity.updateCasterPixelPosition(
            effectRx, effectRy, casterRx, casterRy,
            casterShiftX, casterShiftY, flyX, flyY
        )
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
