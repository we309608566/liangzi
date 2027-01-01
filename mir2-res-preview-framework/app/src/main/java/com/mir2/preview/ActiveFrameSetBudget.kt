package com.mir2.preview

/**
 * Caps the CPU-side bitmaps handed to the GL uploader as one atomic preview set.
 * The decoded-frame LRU has its own 32 MiB budget; renderer-owned copies are
 * separate allocations and must not be allowed to multiply without a bound.
 */
internal object ActiveFrameSetBudget {
    const val MAX_BYTES = BitmapFrameCache.DEFAULT_MAX_BYTES

    data class Selection(
        val keepHair: Boolean,
        val keepWeapon: Boolean,
        val keepOverlay: Boolean
    )

    /**
     * Preserve the body first, then shed optional layers in reverse visual priority:
     * overlay, weapon, hair. A single body frame is already limited by WilLibrary.
     */
    fun select(
        bodyBytes: Long,
        hairBytes: Long,
        weaponBytes: Long,
        overlayBytes: Long
    ): Selection {
        require(bodyBytes in 1L..MAX_BYTES) { "Body frame exceeds active preview budget: $bodyBytes" }
        require(hairBytes >= 0L && weaponBytes >= 0L && overlayBytes >= 0L)

        var keepHair = hairBytes > 0L
        var keepWeapon = weaponBytes > 0L
        var keepOverlay = overlayBytes > 0L
        var total = bodyBytes + hairBytes + weaponBytes + overlayBytes

        if (total > MAX_BYTES && keepOverlay) {
            total -= overlayBytes
            keepOverlay = false
        }
        if (total > MAX_BYTES && keepWeapon) {
            total -= weaponBytes
            keepWeapon = false
        }
        if (total > MAX_BYTES && keepHair) {
            total -= hairBytes
            keepHair = false
        }
        check(total <= MAX_BYTES) { "Active preview frame set exceeds $MAX_BYTES bytes" }
        return Selection(keepHair, keepWeapon, keepOverlay)
    }
}
