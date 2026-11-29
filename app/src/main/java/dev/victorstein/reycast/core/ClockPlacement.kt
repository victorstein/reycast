package dev.victorstein.reycast.core

object ClockPlacement {
    data class Split(val dayLeft: Int, val timeLeft: Int)

    /** The day ends just left of the top cutout and the time starts just right of it; with no cutout, both sit around the centre. */
    fun split(screenWidth: Int, dayWidth: Int, cutoutLeft: Int?, cutoutRight: Int?, gap: Int): Split {
        if (cutoutLeft == null || cutoutRight == null) {
            val centre = screenWidth / 2
            return Split(dayLeft = centre - gap / 2 - dayWidth, timeLeft = centre + gap / 2)
        }
        return Split(dayLeft = cutoutLeft - gap - dayWidth, timeLeft = cutoutRight + gap)
    }
}
