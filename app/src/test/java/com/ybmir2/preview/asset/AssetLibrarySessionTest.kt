package com.ybmir2.preview.asset

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AssetLibrarySessionTest {
    private class TestResource(
        private val failure: Throwable? = null,
        private val onClose: () -> Unit = {}
    ) : AutoCloseable {
        var closeCount = 0
            private set

        override fun close() {
            closeCount++
            onClose()
            failure?.let { throw it }
        }
    }

    @Test fun closeAttemptsEveryResourceAndReturnsFirstFailure() {
        val firstFailure = IllegalStateException("first close failed")
        val secondFailure = IllegalArgumentException("second close failed")
        val first = TestResource(firstFailure)
        val second = TestResource(secondFailure)

        val thrown = closeResources(listOf(first, second))

        assertSame(firstFailure, thrown)
        assertEquals(listOf(secondFailure), thrown!!.suppressed.toList())
        assertEquals(1, first.closeCount)
        assertEquals(1, second.closeCount)
    }

    @Test fun originalOpenFailureIsPreservedWhenResourceCloseFails() {
        val openFailure = AssertionError("open failed")
        val closeFailure = IllegalStateException("close failed")
        val first = TestResource(closeFailure)
        val second = TestResource()

        val retained = closeResources(listOf(first, second), openFailure)

        assertSame(openFailure, retained)
        assertEquals(listOf(closeFailure), openFailure.suppressed.toList())
        assertEquals(1, first.closeCount)
        assertEquals(1, second.closeCount)
    }

    @Test fun repeatedSameFailureDoesNotCauseSelfSuppression() {
        val sharedFailure = IllegalStateException("shared failure")
        val first = TestResource(sharedFailure)
        val second = TestResource(sharedFailure)

        val thrown = closeResources(listOf(first, second))

        assertSame(sharedFailure, thrown)
        assertEquals(emptyList<Throwable>(), thrown!!.suppressed.toList())
        assertEquals(1, first.closeCount)
        assertEquals(1, second.closeCount)
    }

    @Test fun closeStillAttemptsRemainingResourcesAfterError() {
        val fatalFailure = AssertionError("fatal close failure")
        val first = TestResource(fatalFailure)
        val second = TestResource()

        val thrown = closeResources(listOf(first, second))

        assertSame(fatalFailure, thrown)
        assertEquals(1, first.closeCount)
        assertEquals(1, second.closeCount)
    }
}
