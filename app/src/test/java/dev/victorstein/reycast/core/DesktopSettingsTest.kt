package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopSettingsTest {
    @Test
    fun parsesEverything() {
        val s = DesktopSettings.parse(
            """
            # comment
            weather.label = Springfield
            weather.latitude=39.78
            weather.longitude=-89.65

            calendar.skip=Team Vacations
            calendar.skip = Birthdays, Holidays
            """.trimIndent(),
        )
        assertEquals("Springfield", s.weatherLabel)
        assertEquals(39.78, s.latitude!!, 0.0)
        assertEquals(-89.65, s.longitude!!, 0.0)
        assertTrue(s.hasWeather)
        assertEquals(listOf("Team Vacations", "Birthdays, Holidays"), s.skippedCalendars)
    }

    @Test
    fun emptyMeansNoWeatherAndNothingSkipped() {
        val s = DesktopSettings.parse("")
        assertFalse(s.hasWeather)
        assertEquals("Weather", s.weatherLabel)
        assertEquals(emptyList<String>(), s.skippedCalendars)
    }

    @Test
    fun badNumbersMeanNoWeather() {
        val s = DesktopSettings.parse("weather.latitude=north\nweather.longitude=-89.65")
        assertNull(s.latitude)
        assertFalse(s.hasWeather)
    }
}
