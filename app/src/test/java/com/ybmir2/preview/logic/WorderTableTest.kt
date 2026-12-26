package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class WorderTableTest {
    @Test fun containsBothCompleteDelphiSexTables() {
        assertEquals(600, WorderTable.valuesForSex(0)?.size)
        assertEquals(600, WorderTable.valuesForSex(1)?.size)
        assertNotNull(WorderTable.valuesForSex(0))
        assertNotNull(WorderTable.valuesForSex(1))
    }

    @Test fun resolvesKnownSourceEntriesAndRejectsOutOfRange() {
        assertEquals(0, WorderTable.order(0, 0))
        assertEquals(0, WorderTable.order(1, 0))
        assertEquals(1, WorderTable.order(0, 8))
        assertEquals(1, WorderTable.order(1, 8))
        assertNull(WorderTable.order(-1, 0))
        assertNull(WorderTable.order(0, 600))
    }
}
