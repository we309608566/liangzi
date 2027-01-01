package com.mir2.preview

data class WeaponAssetRequest(
    /** g_WWeapons array slot selected by the original GetWWeaponImg. */
    val librarySlot: Int,
    val libraryName: String,
    val relativeWilPath: String,
    val imageIndex: Int
)

/**
 * Exact primary MShare.GetWWeaponImg(Weapon, sex, nFrame) index dispatch.
 * The sex argument is intentionally absent: the source function does not use it.
 */
object WeaponAssetResolver {
    fun resolve(weaponFeature: Int, frameInHumSet: Int): WeaponAssetRequest? {
        if (weaponFeature !in 0..255 || frameInHumSet !in 0 until HumLayerResolver.FRAMES_PER_DIRECTION_SET) return null
        val (slot, baseFeature, libraryName, path) = when (weaponFeature) {
            in 0..75 -> listOf(0, 0, "Weapon", "Data/Weapon.wil")
            in 76..117 -> listOf(1, 76, "Weapon2", "Data/Weapon2.wil")
            in 118..199 -> listOf(2, 118, "Weapon3", "Data/Weapon3.wil")
            else -> listOf(3, 200, "@g_WWeapons[3]", "g_WWeapons[3] (filename unresolved)")
        }
        return WeaponAssetRequest(
            librarySlot = slot as Int,
            libraryName = libraryName as String,
            relativeWilPath = path as String,
            imageIndex = HumLayerResolver.FRAMES_PER_DIRECTION_SET * (weaponFeature - (baseFeature as Int)) + frameInHumSet
        )
    }
}
