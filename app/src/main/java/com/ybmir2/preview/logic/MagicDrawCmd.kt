package com.ybmir2.preview.logic

/**
 * Resolved per-instance draw data for one fixed-position Magic animation.
 *
 * assetKey selects the exact WIL/WIX library through HumLibraryRegistry;
 * spriteIndex is the absolute frame index within that library.
 * drawX/drawY are the entity's fixed scene coordinates, not MagicDef fields.
 * layer is an internal sort key whose original-client meaning remains unverified.
 */
data class MagicDrawCmd(
    val assetKey: String,
    val spriteIndex: Int,
    val drawX: Int,
    val drawY: Int,
    val layer: Int
)
