package com.ybmir2.preview.resource

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SpriteFrameTest {
    @Test fun byteSizeUsesDecodedRgbaBytes() {
        val frame = SpriteFrame(3, 2, ByteArray(3 * 2 * 4))
        assertEquals(24L, frame.byteSize())
    }

    @Test fun zeroWidthIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            SpriteFrame(0, 2, ByteArray(0))
        }
    }

    @Test fun zeroHeightIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            SpriteFrame(2, 0, ByteArray(0))
        }
    }

    @Test fun mismatchedPixelBufferIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            SpriteFrame(2, 2, ByteArray(15))
        }
    }
}
