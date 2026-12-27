package com.ybmir2.preview.logic

/**
 * Scene-level owner for independent, fixed-position Magic animations.
 *
 * The manager owns lifecycle only. Rendering and native texture pinning remain
 * in the scene renderer; HumSpellCastRuntime is deliberately not referenced.
 */
object MagicEntityManager {
    private val entities = mutableListOf<MagicEntity>()

    @Synchronized
    fun add(entity: MagicEntity) {
        entities += entity
    }

    @Synchronized
    fun createMagic(magicId: Int, x: Int, y: Int): MagicEntity {
        val def = MagicResourceLookup.getMagicDef(magicId).copy(x = x, y = y)
        return MagicEntity(def).also { entities += it }
    }

    @Synchronized
    fun tick(nowMs: Long) {
        entities.forEach { it.tick(nowMs) }
        entities.removeAll { it.finished }
    }

    @Synchronized
    fun getRenderList(): List<MagicEntity> =
        entities.sortedWith(compareBy<MagicEntity> { it.def.layer }.thenBy { it.def.y }.thenBy { it.def.x })

    @Synchronized
    fun clear() {
        entities.clear()
    }

    @Synchronized
    fun size(): Int = entities.size
}
