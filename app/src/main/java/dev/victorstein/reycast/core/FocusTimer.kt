package dev.victorstein.reycast.core

/** A Pomodoro countdown on a caller-supplied clock; idle until started, idle again once finished. */
class FocusTimer(val durationMs: Long = 25 * 60_000L) {
    private var endsAtMs: Long? = null

    fun start(nowMs: Long) {
        if (endsAtMs == null) endsAtMs = nowMs + durationMs
    }

    fun reset() {
        endsAtMs = null
    }

    fun isRunning(): Boolean = endsAtMs != null

    fun remainingMs(nowMs: Long): Long = endsAtMs?.let { (it - nowMs).coerceAtLeast(0) } ?: durationMs

    fun fraction(nowMs: Long): Float = remainingMs(nowMs).toFloat() / durationMs

    fun finishIfDue(nowMs: Long): Boolean {
        val end = endsAtMs ?: return false
        if (nowMs < end) return false
        endsAtMs = null
        return true
    }
}
