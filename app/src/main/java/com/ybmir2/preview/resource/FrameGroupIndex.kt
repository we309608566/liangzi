package com.ybmir2.preview.resource

/**
 * WIL stores sprites, not verified semantic animation groups.
 * Keep this index empty until an original-client mapping table is validated.
 * Never invent walk/attack/monster/skill ranges from global frame numbers.
 */
object FrameGroupIndex {
    fun buildIndexForWil(wilName: String): List<FrameGroupDef> = emptyList()
}
