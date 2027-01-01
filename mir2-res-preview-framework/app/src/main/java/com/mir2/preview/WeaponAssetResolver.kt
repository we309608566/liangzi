package com.mir2.preview

data class WeaponAssetRequest(
    val fileIndex: Int,
    val usesBaseWeaponLibrary: Boolean,
    val relativeWilPath: String?,
    val imageIndex: Int
)

/**
 * Original GetWWeaponImg(Weapon, sex, currentHumFrame) indexing.
 * Base and dynamic library paths follow the original GetWWeaponImg implementation;
 * dynamic WeaponImageDir is confirmed as .\\Graphics\\Weapon\\ in ClMain.pas.
 */
object WeaponAssetResolver {
    fun resolve(weaponFeature: Int, sex: Int, frameInHumSet: Int): WeaponAssetRequest? {
        if (weaponFeature < 0 || sex !in 0..1 || frameInHumSet !in 0..599) return null
        val fileIndex = (weaponFeature - sex) / 2
        if (fileIndex < 0) return null

        return if (fileIndex < 100) {
            WeaponAssetRequest(
                fileIndex = fileIndex,
                usesBaseWeaponLibrary = true,
                relativeWilPath = "Data/Weapon.wil",
                imageIndex = 600 * weaponFeature + frameInHumSet
            )
        } else {
            WeaponAssetRequest(
                fileIndex = fileIndex,
                usesBaseWeaponLibrary = false,
                relativeWilPath = "Graphics/Weapon/$fileIndex.wil",
                imageIndex = 600 * sex + frameInHumSet
            )
        }
    }
}
