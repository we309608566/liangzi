package com.mir2.preview

data class WeaponAssetRequest(
    /** Original GetWWeaponImg FileIdx = (Weapon - sex) div 2. */
    val librarySlot: Int,
    val libraryName: String,
    val relativeWilPath: String,
    val imageIndex: Int
)

/**
 * Exact second-priority original TfrmMain.GetWWeaponImg(Weapon, sex, nFrame)
 * from lzxsz/MIR2, GameOfMir/MirClient/ClMain.pas, pinned commit
 * 98711dad31567d9a7e272956f6c5a2487000848.
 *
 * FileIdx < 100 uses the single g_WWeaponImages component (Data/Weapon.wil)
 * and indexes HUMANFRAME * Weapon + nFrame. FileIdx >= 100 uses the dynamic
 * Graphics/Weapon/FileIdx.wil file and indexes HUMANFRAME * sex + nFrame.
 * Weapon2/Weapon3 are not part of this original function and are not selected.
 */
object WeaponAssetResolver {
    fun resolve(weaponFeature: Int, sex: Int, frameInHumSet: Int): WeaponAssetRequest? {
        if (weaponFeature !in 0..255 || sex !in 0..1 ||
            frameInHumSet !in 0 until HumLayerResolver.FRAMES_PER_DIRECTION_SET) return null

        // Kotlin integer division truncates toward zero, matching Delphi div.
        val fileIndex = (weaponFeature - sex) / 2
        return if (fileIndex < 100) {
            WeaponAssetRequest(
                librarySlot = 0,
                libraryName = "Weapon",
                relativeWilPath = "Data/Weapon.wil",
                imageIndex = HumLayerResolver.FRAMES_PER_DIRECTION_SET * weaponFeature + frameInHumSet
            )
        } else {
            WeaponAssetRequest(
                librarySlot = fileIndex,
                libraryName = fileIndex.toString(),
                relativeWilPath = "Graphics/Weapon/$fileIndex.wil",
                imageIndex = HumLayerResolver.FRAMES_PER_DIRECTION_SET * sex + frameInHumSet
            )
        }
    }
}
