package com.mir2.preview

import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.zip.InflaterInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pixel-level checks against real Mon12/Mon14 LFS records from the anniversary client repository. */
class RealMonsterWilPayloadTest {
    @Test
    fun decodesRealMon14FixedEffectFrame410() {
        withRealFrame("/mon14-real-frame-410.wil.zlib.b64") { library ->
            assertEquals(1, library.indexEntryCount)
            val info = library.frameInfo(0)
            assertEquals(40, info.width)
            assertEquals(41, info.height)
            assertEquals(6, info.drawX)
            assertEquals(-13, info.drawY)
            assertEquals(0xffa59484.toInt(), library.pixelArgbAt(0, 10, 10))
        }
    }

    @Test
    fun decodesRealMon14DeathOverlayFrame730() {
        withRealFrame("/mon14-real-frame-730.wil.zlib.b64") { library ->
            assertTrue(library.hasValidFrame(0))
            val info = library.frameInfo(0)
            assertEquals(36, info.width)
            assertEquals(34, info.height)
            assertEquals(6, info.drawX)
            assertEquals(-20, info.drawY)
            assertEquals(0xffcebd7b.toInt(), library.pixelArgbAt(0, 18, 17))
        }
    }

    @Test
    fun decodesRealMon12FlyingSpiderDeathOverlayFrame1420() {
        withRealFrame("/mon12-real-frame-1420.wil.zlib.b64") { library ->
            assertTrue(library.hasValidFrame(0))
            val info = library.frameInfo(0)
            assertEquals(128, info.width)
            assertEquals(167, info.height)
            assertEquals(-31, info.drawX)
            assertEquals(-129, info.drawY)
            assertEquals(0xff7722cc.toInt(), library.pixelArgbAt(0, 64, 83))
        }
    }

    private fun withRealFrame(resource: String, block: (WilLibrary) -> Unit) {
        val compressed = javaClass.getResourceAsStream(resource)!!.use {
            Base64.getDecoder().decode(it.bufferedReader(Charsets.US_ASCII).readText().trim())
        }
        val wilBytes = InflaterInputStream(ByteArrayInputStream(compressed)).use { it.readBytes() }
        val wixBytes = javaClass.getResourceAsStream("/real-single-frame.wix.b64")!!.use {
            Base64.getDecoder().decode(it.bufferedReader(Charsets.US_ASCII).readText().trim())
        }
        val directory = Files.createTempDirectory("mir2-real-monster-frame-").toFile()
        val wil = File(directory, "RealFrame.wil")
        val wix = File(directory, "RealFrame.wix")
        try {
            wil.writeBytes(wilBytes)
            wix.writeBytes(wixBytes)
            WilLibrary(wil, wix).use(block)
        } finally {
            directory.deleteRecursively()
        }
    }
}
