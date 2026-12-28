package com.ybmir2.preview.resource

import org.junit.Assert.assertThrows
import org.junit.Test

class FrameGroupDefTest {
    @Test fun rejectsNegativeGroupIndex() {
        assertThrows(IllegalArgumentException::class.java) {
            FrameGroupDef(-1, "g", "a.wil", 0, 1, 100, 0)
        }
    }

    @Test fun rejectsNegativeStartFrame() {
        assertThrows(IllegalArgumentException::class.java) {
            FrameGroupDef(0, "g", "a.wil", -1, 1, 100, 0)
        }
    }

    @Test fun rejectsNegativeFrameCount() {
        assertThrows(IllegalArgumentException::class.java) {
            FrameGroupDef(0, "g", "a.wil", 0, -1, 100, 0)
        }
    }

    @Test fun rejectsNonPositiveFrameInterval() {
        assertThrows(IllegalArgumentException::class.java) {
            FrameGroupDef(0, "g", "a.wil", 0, 1, 0, 0)
        }
    }

    @Test fun rejectsGlobalFrameRangeOverflow() {
        assertThrows(ArithmeticException::class.java) {
            FrameGroupDef(0, "g", "a.wil", Int.MAX_VALUE, 1, 100, 0)
        }
    }

    @Test fun allowsEmptyGroupAtMaximumStartIndex() {
        FrameGroupDef(0, "empty", "a.wil", Int.MAX_VALUE, 0, 100, 0)
    }
}
