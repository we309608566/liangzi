package com.mir2.preview

data class WeaponAssetRequest(
    /** g_WWeapons array slot selected by the original GetWWeaponImg. */
    val librarySlot: Int,
    val libraryName: String,
    val relativeWilPath: String,
    val imageIndex: Int
)

/**
 * Exact primary MShare.GetWWeaponImg(Weapon, sex, nFrame) index dispatch from
 * mir2-applem2 MShare.pas, commit 357777f8aaa35f3fb519d33e0105e5d6299e0ef1.
 * The sex argument is intentionally absent: the source function does not use it.
 * Data/Weapon, Weapon2 and Weapon3 are paired by the observed stems and counts;
 * g_WWeapons[3] remains unresolved and is never redirected to a guessed path.
 */
object WeaponAssetResolver {
    private data class Mapping(
        val slot: Int,
        val baseFeature: Int,
        val libraryName: String,
        val path: String
    )

    fun resolve(weaponFeature: Int, frameInHumSet: Int): WeaponAssetRequest? {
        if (weaponFeature !in 0..255 || frameInHumSet !in 0 until HumLayerResolver.FRAMES_PER_DIRECTION_SET) return null
        val mapping = when (weaponFeature) {
            in 0..75 -> Mapping(0, 0, "Weapon", "Data/Weapon.wil")
            in 76..117 -> Mapping(1, 76, "Weapon2", "Data/Weapon2.wil")
            in 118..199 -> Mapping(2, 118, "Weapon3", "Data/Weapon3.wil")
            else -> Mapping(3, 200, "@g_WWeapons[3]", "g_WWeapons[3] (filename unresolved)")
        }
        return WeaponAssetRequest(
            librarySlot = mapping.slot,
            libraryName = mapping.libraryName,
            relativeWilPath = mapping.path,
            imageIndex = HumLayerResolver.FRAMES_PER_DIRECTION_SET * (weaponFeature - mapping.baseFeature) + frameInHumSet
        )
    }
}
