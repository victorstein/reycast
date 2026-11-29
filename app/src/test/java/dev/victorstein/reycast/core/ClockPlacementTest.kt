package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockPlacementTest {
    @Test
    fun dayLeftOfTheNotchTimeRightOfIt() =
        assertEquals(ClockPlacement.Split(dayLeft = 1393 - 16 - 200, timeLeft = 1567 + 16), ClockPlacement.split(2960, 200, 1393, 1567, gap = 16))

    @Test
    fun withoutANotchThePairIsCentred() =
        assertEquals(ClockPlacement.Split(dayLeft = 1000 - 8 - 200, timeLeft = 1000 + 8), ClockPlacement.split(2000, 200, null, null, gap = 16))
}
