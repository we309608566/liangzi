package com.mir2.preview

/** Returns only full groups whose every WIX slot contains an image. */
object CompleteFrameGroupValidator {
    fun completeGroups(
        indexEntryCount: Int,
        groupSize: Int,
        hasImage: (Int) -> Boolean
    ): Set<Int> {
        if (indexEntryCount <= 0 || groupSize <= 0) return emptySet()
        val groupCount = indexEntryCount / groupSize
        return (0 until groupCount).filterTo(linkedSetOf()) { group ->
            val start = group * groupSize
            (start until start + groupSize).all(hasImage)
        }
    }
}
