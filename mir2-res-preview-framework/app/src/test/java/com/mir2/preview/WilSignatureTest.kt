package com.mir2.preview

import java.io.File
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WilSignatureTest {
    @Test
    fun rejectsWiliSignatureBeforeParsingStandardWilHeader() {
        val wil = File.createTempFile("mir2-wili-", ".wil")
        val wix = File.createTempFile("mir2-wili-", ".wix")
        try {
            val bytes = ByteArray(1080)
            "WILI".toByteArray(Charsets.US_ASCII).copyInto(bytes, 0)
            wil.writeBytes(bytes)
            wix.writeBytes(ByteArray(64))

            val failure = try {
                WilLibrary(wil, wix)
                null
            } catch (error: IllegalArgumentException) {
                error
            }
            assertNotNull(failure)
            assertTrue(failure!!.message.orEmpty().contains("WILI"))
        } finally {
            wil.delete()
            wix.delete()
        }
    }
}
