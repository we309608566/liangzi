package com.ybmir2.engine.client.action

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MirActionResolverTest {
    @Test fun monsterDirectionRangeIsExplicitButFrameLayoutRemainsUnverified() {
        assertTrue(MirActionResolver.isDirectionValid(false, 0))
        assertTrue(MirActionResolver.isDirectionValid(false, 3))
        assertFalse(MirActionResolver.isDirectionValid(false, 4))
        assertNull(MirActionResolver.resolve(false, ActionDefine.IDLE, 0))
        assertNull(MirActionResolver.resolve(false, ActionDefine.IDLE, 4))
    }

    @Test fun playerDirectionRangeIsEightWayButFrameLayoutRemainsUnverified() {
        assertTrue(MirActionResolver.isDirectionValid(true, 0))
        assertTrue(MirActionResolver.isDirectionValid(true, 7))
        assertFalse(MirActionResolver.isDirectionValid(true, 8))
        assertNull(MirActionResolver.resolve(true, ActionDefine.IDLE, 7))
    }

    @Test fun noUnverifiedActionSpecIsExposed() {
        ActionDefine.values().forEach { action ->
            assertNull(MirActionResolver.spec(true, action))
            assertNull(MirActionResolver.spec(false, action))
        }
    }
}
