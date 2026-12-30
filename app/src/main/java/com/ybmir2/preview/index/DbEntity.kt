package com.ybmir2.preview.index

data class MagicItem(
    val magId: Int,
    val name: String,
    val effectType: Int,
    val effect: Int
)

data class MonsterItem(
    val name: String,
    val appr: Int
)

sealed interface CatalogItem {
    val displayName: String
    val mappingId: Int
    data class Magic(val item: MagicItem) : CatalogItem {
        override val displayName: String get() = item.name
        override val mappingId: Int get() = item.effect
    }
    data class Monster(val item: MonsterItem) : CatalogItem {
        override val displayName: String get() = item.name
        override val mappingId: Int get() = item.appr
    }
}
