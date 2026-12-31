package com.ybmir2.engine.client.action

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MirActionResolverTest {
    @Test fun monsterDirectionRangeIsExplicit() {
        assertArrayEquals(intArrayOf(0, 1, 2, 3), MirActionResolver.resolve(false, ActionDefine.IDLE, 0))
        assertNull(MirActionResolver.resolve(false, ActionDefine.IDLE, 4))
    }

    @Test fun playerDirectionRangeIsEightWay() {
        assertArrayEquals(intArrayOf(28, 29, 30, 31), MirActionResolver.resolve(true, ActionDefine.IDLE, 7))
    }
}
