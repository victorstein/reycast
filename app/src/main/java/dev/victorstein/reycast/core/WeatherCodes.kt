package dev.victorstein.reycast.core

/** WMO weather interpretation codes, as Open-Meteo returns them, to a word and a Nerd Font glyph. */
object WeatherCodes {
    data class Condition(val word: String, val glyph: String)

    private fun glyph(codepoint: Int) = String(Character.toChars(codepoint))
    private val CLOUDY = glyph(0xF0590)
    private val RAINY = glyph(0xF0597)
    private val POURING = glyph(0xF0596)

    fun of(code: Int): Condition = when (code) {
        0 -> Condition("Clear", glyph(0xF0599))
        1, 2 -> Condition("Partly cloudy", glyph(0xF0595))
        3 -> Condition("Overcast", CLOUDY)
        45, 48 -> Condition("Fog", glyph(0xF0591))
        in 51..57 -> Condition("Drizzle", RAINY)
        65, 67, 82 -> Condition("Rain", POURING)
        in 61..67, in 80..82 -> Condition("Rain", RAINY)
        in 71..77, 85, 86 -> Condition("Snow", glyph(0xF0598))
        in 95..99 -> Condition("Thunderstorm", glyph(0xF0593))
        else -> Condition("Unknown", CLOUDY)
    }
}
