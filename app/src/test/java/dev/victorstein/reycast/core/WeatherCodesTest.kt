package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherCodesTest {
    private fun g(cp: Int) = String(Character.toChars(cp))

    @Test
    fun mapping() {
        assertEquals(WeatherCodes.Condition("Clear", g(0xF0599)), WeatherCodes.of(0))
        assertEquals("Partly cloudy", WeatherCodes.of(2).word)
        assertEquals("Overcast", WeatherCodes.of(3).word)
        assertEquals(g(0xF0596), WeatherCodes.of(65).glyph)
        assertEquals("Rain", WeatherCodes.of(81).word)
        assertEquals("Thunderstorm", WeatherCodes.of(99).word)
        assertEquals("Unknown", WeatherCodes.of(42).word)
    }
}
