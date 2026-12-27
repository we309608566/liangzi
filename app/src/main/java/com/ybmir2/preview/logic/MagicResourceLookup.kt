package com.ybmir2.preview.logic

/**
 * Registry for explicitly verified Magic animation definitions.
 *
 * The current repository does not contain a Magic.ini sample or a verified
 * ServerMagicCode -> EffectNumber/frame-group schema. Therefore this registry
 * accepts complete definitions from a verified loader/mapping and refuses
 * unknown IDs; it does not invent a default Magic.ini parser or frame ranges.
 */
object MagicResourceLookup {
    private val definitions = linkedMapOf<Int, MagicDef>()

    @Synchronized
    fun register(def: MagicDef) {
        require(!definitions.containsKey(def.magicId)) {
            "Duplicate MagicId: ${def.magicId}"
        }
        definitions[def.magicId] = def
    }

    @Synchronized
    fun replaceAll(defs: Collection<MagicDef>) {
        val next = linkedMapOf<Int, MagicDef>()
        for (def in defs) {
            require(next.put(def.magicId, def) == null) {
                "Duplicate MagicId: ${def.magicId}"
            }
        }
        definitions.clear()
        definitions.putAll(next)
    }

    @Synchronized
    fun getMagicDef(magicId: Int): MagicDef =
        definitions[magicId] ?: throw IllegalArgumentException("MagicId not found: $magicId")

    @Synchronized
    fun all(): List<MagicDef> = definitions.values.toList()

    @Synchronized
    fun clear() {
        definitions.clear()
    }
}
