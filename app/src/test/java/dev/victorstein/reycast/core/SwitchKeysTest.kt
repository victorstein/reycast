package dev.victorstein.reycast.core

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class SwitchKeysTest {
    private val down = KeyEvent.ACTION_DOWN
    private val up = KeyEvent.ACTION_UP

    @Test
    fun altReleaseCommits() {
        assertEquals(SwitchKey.Commit, SwitchKeys.route(KeyEvent.KEYCODE_ALT_LEFT, up, false))
        assertEquals(SwitchKey.Commit, SwitchKeys.route(KeyEvent.KEYCODE_ALT_RIGHT, up, false))
    }

    @Test
    fun tabStepsByShift() {
        assertEquals(SwitchKey.Next, SwitchKeys.route(KeyEvent.KEYCODE_TAB, down, false))
        assertEquals(SwitchKey.Previous, SwitchKeys.route(KeyEvent.KEYCODE_TAB, down, true))
    }

    @Test
    fun escapeCancels() {
        assertEquals(SwitchKey.Cancel, SwitchKeys.route(KeyEvent.KEYCODE_ESCAPE, down, false))
    }

    @Test
    fun tabUpAndEscapeUpAreSwallowed() {
        assertEquals(SwitchKey.Swallow, SwitchKeys.route(KeyEvent.KEYCODE_TAB, up, false))
        assertEquals(SwitchKey.Swallow, SwitchKeys.route(KeyEvent.KEYCODE_ESCAPE, up, false))
    }

    // The app underneath saw Shift go down before the bar opened, so it must see it come up.
    @Test
    fun shiftPassesThrough() {
        assertEquals(SwitchKey.Pass, SwitchKeys.route(KeyEvent.KEYCODE_SHIFT_LEFT, down, true))
        assertEquals(SwitchKey.Pass, SwitchKeys.route(KeyEvent.KEYCODE_SHIFT_RIGHT, up, false))
    }

    @Test
    fun otherKeysPass() {
        assertEquals(SwitchKey.Pass, SwitchKeys.route(KeyEvent.KEYCODE_A, down, false))
    }

    @Test
    fun altDownPasses() {
        assertEquals(SwitchKey.Pass, SwitchKeys.route(KeyEvent.KEYCODE_ALT_LEFT, down, false))
    }
}
