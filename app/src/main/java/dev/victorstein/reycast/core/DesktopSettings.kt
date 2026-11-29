package dev.victorstein.reycast.core

/**
 * Personal dashboard settings, kept out of the repo: `desktop.properties`, pushed to the tablet by
 * scripts/install.sh. `key=value` lines; `calendar.skip` may repeat, one calendar name per line.
 */
data class DesktopSettings(
    val weatherLabel: String,
    val latitude: Double?,
    val longitude: Double?,
    val skippedCalendars: List<String>,
) {
    val hasWeather get() = latitude != null && longitude != null

    companion object {
        fun parse(text: String): DesktopSettings {
            val pairs = text.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") && '=' in it }
                .map { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
                .toList()
            fun value(key: String) = pairs.lastOrNull { it.first == key }?.second
            return DesktopSettings(
                weatherLabel = value("weather.label")?.takeIf { it.isNotEmpty() } ?: "Weather",
                latitude = value("weather.latitude")?.toDoubleOrNull(),
                longitude = value("weather.longitude")?.toDoubleOrNull(),
                skippedCalendars = pairs.filter { it.first == "calendar.skip" && it.second.isNotEmpty() }.map { it.second },
            )
        }
    }
}
