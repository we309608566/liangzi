package com.ybmir2.preview.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProtoAnimResultTest {
    @Test fun parsesResolvedProtocolAnimation() {
        val result = ProtoAnimResult.parseNative("Magic.wil\t128\t12\t1\ttrue\t80")
        assertEquals("Magic.wil", result?.wilName)
        assertEquals(128, result?.startRawIdx)
        assertEquals(12, result?.frameCount)
        assertEquals(1, result?.blendMode)
        assertEquals(true, result?.loop)
        assertEquals(80, result?.frameDelayMs)
    }

    @Test fun rejectsMalformedProtocolResult() {
        assertNull(ProtoAnimResult.parseNative("Magic.wil\t-1\t0\t7\tmaybe\t0"))
    }
}
