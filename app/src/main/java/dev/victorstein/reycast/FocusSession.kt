package dev.victorstein.reycast

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import dev.victorstein.reycast.core.FocusTimer

/**
 * The dashboard's Pomodoro, owned by the process rather than the desktop so it keeps running while the
 * desktop is hidden or recreated. A main-looper callback doesn't advance in deep sleep, so after a sleep
 * the timer ends on the next [checkDue]: at screen-on (the accessibility service) or desktop start. Late
 * by at most the time asleep, never lost (process death aside).
 */
object FocusSession {
    val timer = FocusTimer()
    var onChange: (() -> Unit)? = null
    private val handler = Handler(Looper.getMainLooper())
    private val due = Runnable { checkDue() }

    fun start() {
        if (timer.isRunning()) return
        timer.start(SystemClock.elapsedRealtime())
        handler.postDelayed(due, timer.durationMs)
        onChange?.invoke()
    }

    fun reset() {
        handler.removeCallbacks(due)
        timer.reset()
        onChange?.invoke()
    }

    fun checkDue() {
        if (!timer.finishIfDue(SystemClock.elapsedRealtime())) return
        handler.removeCallbacks(due)
        ReyCastOverlay.accessibilityService?.notice("Focus done · take a break") {}
        onChange?.invoke()
    }
}
