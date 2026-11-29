package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusTimerTest {
    @Test
    fun idleShowsFullDuration() {
        val t = FocusTimer(1500_000)
        assertFalse(t.isRunning())
        assertEquals(1500_000, t.remainingMs(10))
    }

    @Test
    fun countsDownAndNeverNegative() {
        val t = FocusTimer(1000).apply { start(0) }
        assertEquals(400, t.remainingMs(600))
        assertEquals(0, t.remainingMs(5000))
        assertEquals(0.4f, t.fraction(600), 0.001f)
    }

    @Test
    fun startWhileRunningIsIgnored() {
        val t = FocusTimer(1000).apply { start(0); start(500) }
        assertEquals(200, t.remainingMs(800))
    }

    @Test
    fun finishedTimerReportsDoneOnce() {
        val t = FocusTimer(1000).apply { start(0) }
        assertFalse(t.finishIfDue(999))
        assertTrue(t.finishIfDue(1000))
        assertFalse(t.finishIfDue(2000))
        assertFalse(t.isRunning())
    }

    @Test
    fun resetReturnsToIdle() {
        val t = FocusTimer(1000).apply { start(0); reset() }
        assertFalse(t.isRunning())
        assertFalse(t.finishIfDue(5000))
    }
}
