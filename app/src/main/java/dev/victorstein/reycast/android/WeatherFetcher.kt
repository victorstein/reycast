package dev.victorstein.reycast.android

import android.os.Handler
import android.os.SystemClock
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ExecutorService
import kotlin.math.roundToInt

/** The configured city's weather from Open-Meteo (no key); only those fixed coordinates leave the device. */
class WeatherFetcher(
    private val executor: ExecutorService,
    private val mainHandler: Handler,
    latitude: Double,
    longitude: Double,
) {
    private val url = String.format(
        Locale.US,
        "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
            "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1",
        latitude,
        longitude,
    )

    data class Reading(val tempC: Int, val code: Int, val highC: Int, val lowC: Int, val atMs: Long)

    private var inFlight = false

    /** Calls [onDone] on the main thread with the reading to show and whether the latest fetch failed. */
    fun refreshIfOlderThan(maxAgeMs: Long, onDone: (Reading?, Boolean) -> Unit) {
        val current = last
        if (current != null && SystemClock.elapsedRealtime() - current.atMs < maxAgeMs) {
            onDone(current, false)
            return
        }
        if (inFlight) return
        inFlight = true
        // Stamped at request time, so the next 30-minute tick finds it due rather than a few seconds short.
        val requestedAt = SystemClock.elapsedRealtime()
        executor.execute {
            val fresh = try {
                fetch(requestedAt)
            } catch (e: Exception) {
                Log.w(TAG, "weather fetch failed: $e")
                null
            }
            mainHandler.post {
                inFlight = false
                if (fresh != null) last = fresh
                onDone(last, fresh == null)
            }
        }
    }

    private fun fetch(requestedAt: Long): Reading {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val current = json.getJSONObject("current")
            val daily = json.getJSONObject("daily")
            return Reading(
                tempC = current.getDouble("temperature_2m").roundToInt(),
                code = current.getInt("weather_code"),
                highC = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
                lowC = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
                atMs = requestedAt,
            )
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val TAG = "ReyCast"
        private const val TIMEOUT_MS = 10_000
        // Process-wide, so a recreated desktop shows the last reading at once instead of "No weather yet".
        var last: Reading? = null
            private set
    }
}
