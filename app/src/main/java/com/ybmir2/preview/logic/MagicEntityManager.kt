package com.ybmir2.preview.logic

/** Scene-level lifecycle owner for independent, fixed-position Magic animations. */
object MagicEntityManager {
    private val entities = mutableListOf<MagicEntity>()

    @Synchronized
    fun add(entity: MagicEntity) {
        entities += entity
    }

    @Synchronized
    fun createMagic(magicId: Int, x: Int, y: Int): MagicEntity {
        val def = MagicResourceLookup.getMagicDef(magicId)
        return MagicEntity(def, x, y).also { entities += it }
    }

    @Synchronized
    fun tick(nowMs: Long) {
        entities.forEach { it.tick(nowMs) }
        entities.removeAll { it.finished }
    }

    /** Lifecycle manager returns a snapshot; scene renderer owns draw ordering. */
    @Synchronized
    fun getRenderList(): List<MagicEntity> = entities.toList()

    @Synchronized
    fun clear() {
        entities.clear()
    }

    @Synchronized
    fun size(): Int = entities.size
}
