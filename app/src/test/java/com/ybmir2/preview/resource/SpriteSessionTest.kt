package com.ybmir2.preview.resource

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class SpriteSessionTest {
    @Test fun frameKeysUseLocaleIndependentCaseNormalization() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val session = SpriteSession()
            assertEquals("i.wil:7", session.makeFrameKey("I.WIL", 7))
            assertEquals("i.wil:7", session.makeFrameKey("i.wil", 7))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeFrameIndexIsRejected() {
        SpriteSession().makeFrameKey("Hum.wil", -1)
    }
}
