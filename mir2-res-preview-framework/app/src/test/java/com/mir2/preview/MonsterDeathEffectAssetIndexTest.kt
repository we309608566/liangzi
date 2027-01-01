package com.mir2.preview

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The real WIX indexes are copied from the highest-priority anniversary Android
 * port repository we309608566/mir2 at commit
 * 01043bc8557d29cdc2fb4d520bdaf6c7e752e160. WIL payloads are intentionally not
 * fabricated here; runtime still preflights the user's actual WIL record data.
 */
class MonsterDeathEffectAssetIndexTest {
    @Test
    fun originalMon14IndexContainsAllTenExplosionSpiderOverlayFrames() {
        withRealIndex("/mon14-real.wix.b64") { library ->
            assertEquals(780, library.indexEntryCount)
            val effect = MonsterDeathEffectResolver.resolve(36, MonsterActionResolver.resolve(36, 0)!!.actions[MonsterAction.DIE]!!)!!
            assertEquals(730, effect.effect.frameStart)
            assertEquals(10, effect.effect.frameCount)
            assertTrue((effect.effect.frameStart until effect.effect.frameStart + effect.effect.frameCount)
                .all(library::hasImage))

            // ClMain.GetEffectBase mtype 0/1 fixed effect also uses WMon14 frame 410..415.
            for (type in 0..1) {
                val fixed = FixedMagicEffectResolver.resolveClMainType(type)!!
                assertEquals(410, fixed.frameStart)
                assertEquals(6, fixed.frameCount)
                assertTrue((fixed.frameStart until fixed.frameStart + fixed.frameCount).all(library::hasImage))
            }
        }
    }

    @Test
    fun originalMon12IndexContainsAllTwentyFlyingSpiderDeathFrames() {
        withRealIndex("/mon12-real.wix.b64") { library ->
            assertEquals(3610, library.indexEntryCount)
            val die = MonsterActionResolver.resolve(37, 0)!!.actions[MonsterAction.DIE]!!
            val effect = MonsterDeathEffectResolver.resolve(37, die)!!
            assertEquals(1420, effect.effect.frameStart)
            assertEquals(20, effect.effect.frameCount)
            assertTrue(effect.effect.frameStart + effect.effect.frameCount <= library.indexEntryCount)
            assertTrue((effect.effect.frameStart until effect.effect.frameStart + effect.effect.frameCount)
                .all(library::hasImage))
        }
    }

    @Test
    fun originalMagic2IndexContainsBothVerifiedFixedEffectRanges() {
        withRealIndex("/magic2-real.wix.b64") { library ->
            assertEquals(1410, library.indexEntryCount)
            assertTrue((670..679).all(library::hasImage))
            assertTrue((690..699).all(library::hasImage))
        }
    }

    private fun withRealIndex(resource: String, block: (WilLibrary) -> Unit) {
        val wixBytes = javaClass.getResourceAsStream(resource)!!.use { input ->
            Base64.getDecoder().decode(input.bufferedReader().readText().trim())
        }
        val view = ByteBuffer.wrap(wixBytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("#INDX", String(wixBytes.copyOfRange(0, 5), Charsets.US_ASCII))
        val count = view.getInt(44)
        val maxOffset = (0 until count).maxOf { view.getInt(48 + it * 4).toLong() and 0xffffffffL }

        val wil = File.createTempFile("mir2-index-only-", ".wil")
        val wix = File.createTempFile("mir2-index-only-", ".wix")
        try {
            val header = ByteArray(1080)
            "#ILIB".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
            ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(40, 1) // eight-byte image record header
                putInt(44, count)
                putInt(48, 256)
                putInt(52, 1024)
            }
            wil.writeBytes(header)
            RandomAccessFile(wil, "rw").use { it.setLength(maxOffset + 8L) }
            wix.writeBytes(wixBytes)
            WilLibrary(wil, wix).use(block)
        } finally {
            wil.delete()
            wix.delete()
        }
    }
}
