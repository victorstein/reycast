package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockPlacementTest {
    @Test
    fun clockCentredWithoutCutout() = assertEquals(900, ClockPlacement.left(2000, 200, null, null, gap = 16))

    @Test
    fun clockCentredWhenCutoutDoesNotOverlap() = assertEquals(900, ClockPlacement.left(2000, 200, 100, 200, gap = 16))

    @Test
    fun clockMovesRightOfOverlappingCutout() = assertEquals(1580 + 16, ClockPlacement.left(2960, 200, 1393, 1580, gap = 16))
}
