package com.mir2.preview

data class HumBodyAssetRequest(
    /** 0 is the shared Data/Hum.wil component; >=50 are original Graphics/Human file indices. */
    val librarySlot: Int,
    val libraryName: String,
    val relativeWilPath: String,
    val imageIndex: Int
)

/**
 * Original TfrmMain.GetWHumImg(Dress, sex, nFrame) from lzxsz/MIR2,
 * GameOfMir/MirClient/ClMain.pas, pinned commit
 * 98711dad31567d9a7e272956f6c5a2487000848.
 */
object HumBodyAssetResolver {
    fun resolve(dressFeature: Int, sex: Int, frameInHumSet: Int): HumBodyAssetRequest? {
        if (dressFeature !in 0..255 || sex !in 0..1 ||
            frameInHumSet !in 0 until HumLayerResolver.FRAMES_PER_DIRECTION_SET) return null
        // Delphi div truncates toward zero; Kotlin Int division has the same rule.
        val fileIndex = (dressFeature - sex) / 2
        return if (fileIndex < 50) {
            HumBodyAssetRequest(
                librarySlot = 0,
                libraryName = "Hum",
                relativeWilPath = "Data/Hum.wil",
                imageIndex = HumLayerResolver.FRAMES_PER_DIRECTION_SET * dressFeature + frameInHumSet
            )
        } else {
            HumBodyAssetRequest(
                librarySlot = fileIndex,
                libraryName = fileIndex.toString(),
                relativeWilPath = "Graphics/Human/$fileIndex.wil",
                imageIndex = HumLayerResolver.FRAMES_PER_DIRECTION_SET * sex + frameInHumSet
            )
        }
    }
}
