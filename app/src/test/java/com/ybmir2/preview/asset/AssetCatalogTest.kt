package com.ybmir2.preview.asset

import org.junit.Assert.assertEquals
import org.junit.Test

class AssetCatalogTest {
    @Test fun rejectsObservedWiliSignature() {
        assertEquals(AssetCatalog.WilSignature.WILI_UNSUPPORTED,
            AssetCatalog.signatureOf(byteArrayOf(0x57, 0x49, 0x4c, 0x49)))
    }
    @Test fun leavesOtherHeadersUnclassified() {
        assertEquals(AssetCatalog.WilSignature.STANDARD_OR_UNKNOWN,
            AssetCatalog.signatureOf(byteArrayOf(0x23, 0x49, 0x4c, 0x49)))
    }
}
