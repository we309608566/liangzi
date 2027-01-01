package com.mir2.preview

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real Magic2.WIX from the highest-priority anniversary Android port commit. */
class Magic2AssetIndexTest {
    @Test
    fun fixedMagic2TypesTwoAndThreeReferencePopulatedRealIndexSlots() {
        val wixBytes = javaClass.getResourceAsStream("/magic2-real.wix.b64")!!.use { input ->
            Base64.getDecoder().decode(input.bufferedReader().readText().trim())
        }
        assertEquals("#INDX", String(wixBytes.copyOfRange(0, 5), Charsets.US_ASCII))
        val view = ByteBuffer.wrap(wixBytes).order(ByteOrder.LITTLE_ENDIAN)
        val count = view.getInt(44)
        assertEquals(1410, count)
        val maxOffset = (0 until count).maxOf { view.getInt(48 + it * 4).toLong() and 0xffffffffL }

        val wil = File.createTempFile("mir2-magic2-index-only-", ".wil")
        val wix = File.createTempFile("mir2-magic2-real-", ".wix")
        try {
            val header = ByteArray(1080)
            "#ILIB".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
            ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(40, 1)
                putInt(44, count)
                putInt(48, 256)
                putInt(52, 1024)
            }
            wil.writeBytes(header)
            RandomAccessFile(wil, "rw").use { it.setLength(maxOffset + 8L) }
            wix.writeBytes(wixBytes)

            WilLibrary(wil, wix).use { library ->
                for (type in 2..3) {
                    val effect = FixedMagicEffectResolver.resolveClMainType(type)!!
                    assertEquals(if (type == 2) 670 else 690, effect.frameStart)
                    assertEquals(10, effect.frameCount)
                    assertTrue((effect.frameStart until effect.frameStart + effect.frameCount)
                        .all(library::hasImage))
                }
            }
        } finally {
            wil.delete()
            wix.delete()
        }
    }
}
