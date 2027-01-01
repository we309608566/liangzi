package com.mir2.preview

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The primary anniversary repository contains Magic2.WIX but not its matching
 * Magic2.WIL. This test proves only that the real index slots are populated;
 * it deliberately does not claim pixel payloads were decoded.
 */
class Magic2WixIndexTest {
    @Test
    fun fixedMagicEffectRangesArePopulatedInRealAnniversaryMagic2Index() {
        val wix = javaClass.getResourceAsStream("/magic2-real.wix.b64")!!.use { input ->
            Base64.getDecoder().decode(input.bufferedReader(Charsets.US_ASCII).readText().trim())
        }
        assertEquals("#INDX", String(wix.copyOfRange(0, 5), Charsets.US_ASCII))
        val view = ByteBuffer.wrap(wix).order(ByteOrder.LITTLE_ENDIAN)
        val count = view.getInt(44)
        assertEquals(1410, count)

        for (range in listOf(670 until 680, 690 until 700)) {
            for (frame in range) {
                val offset = view.getInt(48 + frame * 4).toLong() and 0xffffffffL
                assertTrue("Magic2 WIX frame $frame is empty or invalid: $offset", offset >= 1080L)
            }
        }
    }
}
