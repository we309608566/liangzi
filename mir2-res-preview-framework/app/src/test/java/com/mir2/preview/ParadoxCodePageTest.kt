package com.mir2.preview

import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Test

class ParadoxCodePageTest {
    @Test
    fun recoversRawBytesFromLegacyIbm437StringAndDecodesCp949() {
        val expected = "리치"
        val cp949 = Charset.forName("MS949")
        val originalBytes = expected.toByteArray(cp949)
        val legacyReaderValue = String(originalBytes, Charset.forName("IBM-437"))
        assertEquals(expected, ParadoxCodePage.decodeLegacyReaderString(legacyReaderValue, cp949))
    }
}
