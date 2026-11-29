package dev.victorstein.reycast

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.os.Handler
import android.os.Looper
import dev.victorstein.reycast.android.CalendarSource
import dev.victorstein.reycast.android.DeviceStatus
import dev.victorstein.reycast.android.MediaWatcher
import dev.victorstein.reycast.android.SystemStats
import dev.victorstein.reycast.android.WeatherFetcher
import dev.victorstein.reycast.core.Agenda
import dev.victorstein.reycast.core.DesktopSettings
import java.io.File
import java.time.ZonedDateTime
import java.util.concurrent.Executors

/** The DeX desktop: the system wallpaper with an Omarchy-style bar in place of Android's status bar. */
class DesktopActivity : Activity() {
    private lateinit var bar: DesktopBar
    private lateinit var dashboard: DesktopDashboard
    private lateinit var deviceStatus: DeviceStatus
    private lateinit var systemStats: SystemStats
    private lateinit var calendar: CalendarSource
    private lateinit var mediaWatcher: MediaWatcher
    private val refreshMedia = object : Runnable {
        override fun run() {
            handler.removeCallbacks(this)
            if (dashboard.tickMedia()) handler.postDelayed(this, MEDIA_TICK_MS)
        }
    }
    private val handler = Handler(Looper.getMainLooper())
    private val weatherExecutor = Executors.newSingleThreadExecutor()
    private var weather: WeatherFetcher? = null
    private val refreshFocus = object : Runnable {
        override fun run() {
            handler.removeCallbacks(this)
            dashboard.showFocus()
            if (FocusSession.timer.isRunning()) handler.postDelayed(this, FOCUS_TICK_MS)
        }
    }
    private val refreshWeather = object : Runnable {
        override fun run() {
            val weather = weather ?: return
            weather.refreshIfOlderThan(WEATHER_MAX_AGE_MS) { reading, failed ->
                dashboard.showWeather(reading, failed)
                // After boot or wake the network is often not back yet; don't wait a whole interval.
                if (failed) {
                    handler.removeCallbacks(this)
                    handler.postDelayed(this, WEATHER_RETRY_MS)
                }
            }
            handler.postDelayed(this, WEATHER_MAX_AGE_MS)
        }
    }
    private val sampleSystem = object : Runnable {
        override fun run() {
            dashboard.showSystem(systemStats.sample())
            handler.postDelayed(this, SYSTEM_SAMPLE_MS)
        }
    }
    private val clockTick = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            bar.tickClock()
            dashboard.tick()
            showToday()
            mediaWatcher.retryIfDenied()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bar = DesktopBar(this)
        dashboard = DesktopDashboard(this)
        systemStats = SystemStats(this)
        val settings = DesktopSettings.parse(
            File(getExternalFilesDir(null), SETTINGS_FILE).takeIf { it.canRead() }?.readText().orEmpty(),
        )
        calendar = CalendarSource(this, settings.skippedCalendars)
        if (settings.hasWeather) weather = WeatherFetcher(weatherExecutor, handler, settings.latitude!!, settings.longitude!!)
        dashboard.showWeatherLabel(settings.weatherLabel)
        mediaWatcher = MediaWatcher(this) { controller ->
            dashboard.showMedia(controller)
            refreshMedia.run()
        }
        deviceStatus = DeviceStatus(this) { state ->
            bar.show(state)
            dashboard.showDevice(state)
        }
        val barHeight = (DesktopBar.HEIGHT_DP * resources.displayMetrics.density).toInt()
        setContentView(FrameLayout(this).apply {
            addView(RainView(this@DesktopActivity), FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            addView(dashboard, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            addView(bar, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, barHeight, Gravity.TOP))
            setOnApplyWindowInsetsListener { view, insets ->
                // As tall as the strip Android keeps clear of app windows, the hidden status bar's height:
                // any taller and a maximized window covers the bar's lower edge.
                val reserved = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
                if (reserved > 0 && bar.layoutParams.height != reserved) {
                    bar.layoutParams = bar.layoutParams.apply { height = reserved }
                }
                bar.placeClock(insets.displayCutout?.boundingRects?.firstOrNull { it.top == 0 })
                view.onApplyWindowInsets(insets)
            }
        })
    }

    override fun onStart() {
        super.onStart()
        val clockChanges = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        registerReceiver(clockTick, clockChanges, RECEIVER_NOT_EXPORTED)
        bar.tickClock()
        dashboard.tick()
        showToday()
        deviceStatus.start()
        sampleSystem.run()
        if (weather == null) dashboard.showNoWeatherLocation() else dashboard.showWeather(WeatherFetcher.last, stale = false)
        refreshWeather.run()
        FocusSession.onChange = refreshFocus::run
        FocusSession.checkDue()
        refreshFocus.run()
        mediaWatcher.start()
    }

    override fun onResume() {
        super.onResume()
        window.insetsController?.apply {
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsets.Type.statusBars())
        }
    }

    // Not onPause: in DeX the desktop stays visible, bar included, while other apps have focus.
    override fun onStop() {
        unregisterReceiver(clockTick)
        deviceStatus.stop()
        handler.removeCallbacks(sampleSystem)
        handler.removeCallbacks(refreshWeather)
        handler.removeCallbacks(refreshFocus)
        FocusSession.onChange = null
        mediaWatcher.stop()
        handler.removeCallbacks(refreshMedia)
        super.onStop()
    }

    private fun showToday() {
        val now = ZonedDateTime.now()
        dashboard.showToday(calendar.around(now)?.let { Agenda.today(it, now, max = TODAY_MAX_EVENTS) })
    }

    override fun onDestroy() {
        weatherExecutor.shutdownNow()
        super.onDestroy()
    }

    private companion object {
        const val SYSTEM_SAMPLE_MS = 2_000L
        const val WEATHER_MAX_AGE_MS = 30 * 60_000L
        const val WEATHER_RETRY_MS = 60_000L
        const val FOCUS_TICK_MS = 1_000L
        const val MEDIA_TICK_MS = 1_000L
        const val TODAY_MAX_EVENTS = 12
        const val SETTINGS_FILE = "desktop.properties"
    }
}
