package dev.victorstein.reycast.core

import android.view.KeyEvent

enum class SwitchKey { Next, Previous, Cancel, Commit, Swallow, Pass }

/** What a key does while the Cmd+Tab switcher is open. Cmd arrives as Alt after the system Meta→Alt remap. */
object SwitchKeys {
    fun route(keyCode: Int, action: Int, shiftHeld: Boolean): SwitchKey {
        val isDown = action == KeyEvent.ACTION_DOWN
        return when (keyCode) {
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> if (isDown) SwitchKey.Pass else SwitchKey.Commit
            KeyEvent.KEYCODE_TAB -> when {
                !isDown -> SwitchKey.Swallow
                shiftHeld -> SwitchKey.Previous
                else -> SwitchKey.Next
            }
            KeyEvent.KEYCODE_ESCAPE -> if (isDown) SwitchKey.Cancel else SwitchKey.Swallow
            else -> SwitchKey.Pass
        }
    }
}
