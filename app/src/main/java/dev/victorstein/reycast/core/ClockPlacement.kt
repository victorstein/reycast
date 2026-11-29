package dev.victorstein.reycast.core

object ClockPlacement {
    /** Centred, unless that would put the clock under the top cutout; then just right of it. */
    fun left(screenWidth: Int, clockWidth: Int, cutoutLeft: Int?, cutoutRight: Int?, gap: Int): Int {
        val centred = (screenWidth - clockWidth) / 2
        if (cutoutLeft == null || cutoutRight == null) return centred
        val overlaps = centred < cutoutRight && centred + clockWidth > cutoutLeft
        return if (overlaps) cutoutRight + gap else centred
    }
}
