package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwitchHistoryTest {
    private val home = "dev.victorstein.reycast"
    private fun history() = SwitchHistory { it == home }

    @Test
    fun newestFocusComesFirst() {
        val h = history()
        h.focused("a")
        h.focused("b")
        h.focused("a")
        assertEquals(listOf("a", "b"), h.entries())
    }

    @Test
    fun focusedReportsWhetherOrderChanged() {
        val h = history()
        assertTrue(h.focused("a"))
        assertFalse(h.focused("a"))
        assertFalse(h.focused(home))
    }

    @Test
    fun excludedPackagesNeverEnter() {
        val h = history()
        h.focused("a")
        h.focused(home)
        assertEquals(listOf("a"), h.entries())
        assertEquals(home, h.currentFocus)
    }

    @Test
    fun syncDropsClosedAppsAndAppendsUnseenOpenOnes() {
        val h = history()
        h.focused("closed")
        h.focused("b")
        h.focused("a")
        assertTrue(h.sync(listOf("b", home, "minimized", "a")))
        assertEquals(listOf("a", "b", "minimized"), h.entries())
        assertFalse(h.sync(listOf("minimized", "a", "b")))
    }

    @Test
    fun initialSelectionSkipsTheFocusedApp() {
        val h = history()
        h.focused("b")
        h.focused("a")
        assertEquals(1, h.initialSelection())
    }

    @Test
    fun initialSelectionFromHomeIsTheLastApp() {
        val h = history()
        h.focused("b")
        h.focused("a")
        h.focused(home)
        assertEquals(0, h.initialSelection())
    }

    @Test
    fun backwardsFromAnAppStartsOnTheOldest() {
        val h = history()
        h.focused("c")
        h.focused("b")
        h.focused("a")
        assertEquals(2, h.initialSelection(-1))
    }

    @Test
    fun backwardsFromHomeStartsOnTheOldest() {
        val h = history()
        h.focused("c")
        h.focused("b")
        h.focused(home)
        assertEquals(1, h.initialSelection(-1))
    }

    @Test
    fun backwardsWithNoOtherApp() {
        val h = history()
        h.focused("a")
        assertEquals(-1, h.initialSelection(-1))
    }

    @Test
    fun initialSelectionWithNoOtherApp() {
        assertEquals(-1, history().initialSelection())
        val h = history()
        h.focused("a")
        assertEquals(-1, h.initialSelection())
    }

    @Test
    fun keepsAtMostTwentyEntries() {
        val h = history()
        (1..25).forEach { h.focused("p$it") }
        assertEquals(20, h.entries().size)
        assertEquals("p25", h.entries().first())
    }

    @Test
    fun roundTripsThroughText() {
        val h = history()
        h.focused("b")
        h.focused("a")
        assertEquals(listOf("a", "b"), SwitchHistory.parse(h.serialize()) { it == home }.entries())
    }

    @Test
    fun parseSkipsBlankDuplicateAndExcludedLines() {
        assertEquals(listOf("a", "b"), SwitchHistory.parse("a\n\nb\na\n$home\n") { it == home }.entries())
    }

    @Test
    fun stepWrapsBothWays() {
        assertEquals(0, SwitchHistory.step(2, +1, 3))
        assertEquals(2, SwitchHistory.step(0, -1, 3))
    }

    @Test
    fun removeDropsAnEntry() {
        val h = history()
        h.focused("b")
        h.focused("a")
        h.remove("b")
        assertEquals(listOf("a"), h.entries())
    }
}
