package com.ybmir2.preview.cache

import org.junit.Assert.assertEquals
import org.junit.Test

class GroupWindowTest {
    @Test fun centersFiveGroupsOnCurrent() {
        assertEquals(listOf(3, 4, 5, 6, 7), GroupWindow.around(5, 12))
    }
    @Test fun clampsAtBeginningAndEnd() {
        assertEquals(listOf(0, 1, 2), GroupWindow.around(0, 3))
        assertEquals(listOf(7, 8, 9), GroupWindow.around(9, 10))
    }
    @Test fun invalidCurrentIsEmpty() {
        assertEquals(emptyList<Int>(), GroupWindow.around(-1, 10))
    }
}
