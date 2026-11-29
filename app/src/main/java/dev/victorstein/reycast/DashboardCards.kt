package dev.victorstein.reycast

import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.Build
import android.os.SystemClock
import android.provider.CalendarContract
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dev.victorstein.reycast.android.SystemStats
import dev.victorstein.reycast.android.WeatherFetcher
import dev.victorstein.reycast.core.Agenda
import dev.victorstein.reycast.core.BarGlyphs
import dev.victorstein.reycast.core.DeviceState
import dev.victorstein.reycast.core.Formats
import dev.victorstein.reycast.core.MonthGrid
import dev.victorstein.reycast.core.WeatherCodes
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun DesktopDashboard.row(card: LinearLayout, label: String): TextView {
    val value = text("", 15f)
    card.addView(LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(text(label, 15f), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(value)
    })
    return value
}

private fun DesktopDashboard.meter(card: LinearLayout, color: Int): Meter = Meter(context, color).also {
    card.addView(it, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(4)).apply {
        topMargin = dp(4)
        bottomMargin = dp(10)
    })
}

class SystemCard(dashboard: DesktopDashboard) {
    private val card = dashboard.card("system")
    private val battery = dashboard.row(card, "Battery")
    private val batteryMeter = dashboard.meter(card, ReyCastColors.GREEN)
    private val memory = dashboard.row(card, "Memory")
    private val memoryMeter = dashboard.meter(card, ReyCastColors.BLUE)
    private val storage = dashboard.row(card, "Storage")
    private val storageMeter = dashboard.meter(card, ReyCastColors.MAUVE)
    private val network = dashboard.row(card, "Network")

    init {
        dashboard.place(card, left = 0.015f, top = 0.06f, width = 0.24f)
        battery.setTextColor(ReyCastColors.GREEN)
    }

    fun showDevice(state: DeviceState) {
        battery.text = if (state.charging) "${state.batteryPercent}% ⚡" else "${state.batteryPercent}%"
        batteryMeter.fraction = state.batteryPercent / 100f
    }

    fun showSystem(s: SystemStats.Snapshot) {
        memory.text = "${Formats.gb(s.memUsed)} / ${Formats.gb(s.memTotal)} GB"
        memoryMeter.fraction = s.memUsed.toFloat() / s.memTotal.coerceAtLeast(1)
        storage.text = "${Formats.gb(s.storageUsed)} / ${Formats.gb(s.storageTotal)} GB"
        storageMeter.fraction = s.storageUsed.toFloat() / s.storageTotal.coerceAtLeast(1)
        network.text = "↓ ${Formats.speed(s.rxPerSec)} ↑ ${Formats.speed(s.txPerSec)}"
    }
}

class AboutCard(dashboard: DesktopDashboard) {
    private val card = dashboard.card("about")
    private val lines = LinearLayout(dashboard.context).apply { orientation = LinearLayout.VERTICAL }
    private val uptime = TextView(dashboard.context)

    init {
        val context = dashboard.context
        val device = Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) ?: Build.MODEL
        card.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(dashboard.text(BarGlyphs.MARK, 40f, ReyCastColors.BLUE).apply { setPadding(0, 0, dashboard.dp(16), 0) })
            addView(lines)
        })
        lines.addView(line(dashboard, "device", device))
        lines.addView(line(dashboard, "android", Build.VERSION.RELEASE))
        lines.addView(line(dashboard, "uptime", "", uptime))
        lines.addView(line(dashboard, "theme", "Catppuccin Mocha"))
        dashboard.place(card, left = 0.015f, top = 0.54f, width = 0.24f)
    }

    fun showSystem(s: SystemStats.Snapshot) {
        uptime.text = Formats.uptime(s.uptimeMs)
    }

    private fun line(dashboard: DesktopDashboard, key: String, value: String, valueView: TextView? = null) =
        LinearLayout(dashboard.context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(dashboard.text(key, 15f, ReyCastColors.BLUE).apply { setPadding(0, 0, dashboard.dp(10), 0) })
            addView((valueView ?: TextView(context)).also {
                it.text = value
                it.setTextColor(ReyCastColors.TEXT)
                it.textSize = 15f
                it.typeface = ReyCastFont.get(context)
            })
        }
}

class WeatherCard(dashboard: DesktopDashboard) {
    private val card = dashboard.card("weather")
    private val label = card.getChildAt(0) as TextView
    private val temperature = dashboard.text("—°", 36f)
    private val glyph = dashboard.text("", 32f, ReyCastColors.PEACH)
    private val condition = dashboard.text("No weather yet", 15f, ReyCastColors.OVERLAY0)

    init {
        card.addView(LinearLayout(dashboard.context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(temperature, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(glyph)
        })
        card.addView(condition)
        dashboard.place(card, right = 0.015f, top = 0.06f, width = 0.24f)
    }

    fun setLabel(text: String) {
        label.text = text.uppercase(Locale.getDefault())
    }

    fun showNoLocation() {
        temperature.text = "—°"
        glyph.text = ""
        condition.text = "No location in desktop.properties"
    }

    fun show(reading: WeatherFetcher.Reading?, stale: Boolean) {
        if (reading == null) {
            temperature.text = "—°"
            glyph.text = ""
            condition.text = "No weather yet"
            return
        }
        val weather = WeatherCodes.of(reading.code)
        temperature.text = "${reading.tempC}°"
        glyph.text = weather.glyph
        condition.text = "${weather.word} · H ${reading.highC}° L ${reading.lowC}°" + if (stale) " · stale" else ""
    }
}

class CalendarCard(private val dashboard: DesktopDashboard) {
    private val card = dashboard.card("")
    private val title = card.getChildAt(0) as TextView
    private val grid = LinearLayout(dashboard.context).apply { orientation = LinearLayout.VERTICAL }
    private var shownMonth: YearMonth? = null
    private var shownDay: LocalDate? = null

    init {
        card.addView(grid)
        dashboard.place(card, left = 0.015f, top = 0.29f, width = 0.24f)
    }

    fun show(today: LocalDate) {
        if (today == shownDay) return
        shownDay = today
        val month = YearMonth.from(today)
        shownMonth = month
        title.text = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())).uppercase(Locale.getDefault())
        grid.removeAllViews()
        grid.addView(week("SMTWTFS".map { cell(it.toString(), ReyCastColors.OVERLAY0) }))
        MonthGrid.of(month, today).chunked(7).forEach { days ->
            grid.addView(week(days.map { day ->
                when {
                    day.today -> cell("${day.day}", ReyCastColors.BASE).apply { setBackgroundColor(ReyCastColors.BLUE) }
                    day.inMonth -> cell("${day.day}", ReyCastColors.TEXT)
                    else -> cell("${day.day}", ReyCastColors.SURFACE1)
                }
            }))
        }
    }

    private fun week(cells: List<TextView>) = LinearLayout(dashboard.context).apply {
        orientation = LinearLayout.HORIZONTAL
        cells.forEach { addView(it, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)) }
    }

    private fun cell(value: String, color: Int) = dashboard.text(value, 14f, color).apply {
        gravity = Gravity.CENTER
        setPadding(0, dashboard.dp(3), 0, dashboard.dp(3))
    }
}

class FocusCard(private val dashboard: DesktopDashboard) {
    private val card = dashboard.card("focus")
    private val ring = FocusRing(dashboard.context, dashboard.dp(6).toFloat())
    private val remaining = dashboard.text("", 22f).apply { gravity = Gravity.CENTER }

    init {
        card.gravity = Gravity.CENTER_HORIZONTAL
        val size = dashboard.dp(136)
        card.addView(FrameLayout(dashboard.context).apply {
            addView(ring, FrameLayout.LayoutParams(size, size))
            addView(remaining, FrameLayout.LayoutParams(size, size))
        }, LinearLayout.LayoutParams(size, size).apply { bottomMargin = dashboard.dp(10) })
        card.addView(LinearLayout(dashboard.context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(button("start", FocusSession::start))
            addView(button("reset", FocusSession::reset))
        })
        dashboard.place(card, left = 0.425f, bottom = 0.09f, width = 0.15f)
    }

    fun show() {
        val now = SystemClock.elapsedRealtime()
        ring.fraction = FocusSession.timer.fraction(now)
        remaining.text = Formats.mmss(FocusSession.timer.remainingMs(now))
    }

    private fun button(label: String, onClick: () -> Unit) = dashboard.text(label, 14f).apply {
        background = GradientDrawable().apply { setStroke(dashboard.dp(1), ReyCastColors.SURFACE1) }
        setPadding(dashboard.dp(10), dashboard.dp(3), dashboard.dp(10), dashboard.dp(3))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dashboard.dp(4)
            marginEnd = dashboard.dp(4)
        }
        setOnClickListener { onClick() }
    }
}

class MediaCard(private val dashboard: DesktopDashboard) {
    private val card = dashboard.card("now playing")
    private val art = ImageView(dashboard.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
    private val title = dashboard.text("", 16f).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END }
    private val artist = dashboard.text("", 15f, ReyCastColors.OVERLAY0).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.END }
    private val playPause = control(PLAY) {
        val controller = controller
        when {
            controller == null -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            isPlaying(controller) -> controller.transportControls.pause()
            else -> controller.transportControls.play()
        }
    }
    private val progress = Meter(dashboard.context, ReyCastColors.MAUVE)
    private val placeholderArt = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(ReyCastColors.MAUVE, ReyCastColors.BLUE))
    private var controller: MediaController? = null
    // Cached on each change: reading them from the controller is a binder call, and metadata carries the art.
    private var state: PlaybackState? = null
    private var durationMs = 0L

    init {
        val artSize = dashboard.dp(84)
        card.addView(LinearLayout(dashboard.context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(art, LinearLayout.LayoutParams(artSize, artSize).apply { marginEnd = dashboard.dp(14) })
            addView(LinearLayout(dashboard.context).apply {
                orientation = LinearLayout.VERTICAL
                addView(title)
                addView(artist)
                addView(LinearLayout(dashboard.context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    addView(control(PREVIOUS) { controller?.transportControls?.skipToPrevious() ?: mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) })
                    addView(playPause)
                    addView(control(NEXT) { controller?.transportControls?.skipToNext() ?: mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) })
                })
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        })
        card.addView(progress, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dashboard.dp(3)).apply {
            topMargin = dashboard.dp(12)
        })
        dashboard.place(card, left = 0.015f, bottom = 0.09f, width = 0.24f)
        showLastTrack()
    }

    fun show(controller: MediaController?) {
        this.controller = controller
        if (controller == null) {
            state = null
            showLastTrack()
            return
        }
        val metadata = controller.metadata
        state = controller.playbackState
        durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        lastTrack = Track(
            title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            art = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART),
        )
        showLastTrack()
        playPause.text = if (state?.state == PlaybackState.STATE_PLAYING) PAUSE else PLAY
        tickProgress()
    }

    /** True while playing, so the caller keeps ticking once a second. */
    fun tickProgress(): Boolean {
        if (controller == null) return false
        val state = state ?: return false
        val playing = state.state == PlaybackState.STATE_PLAYING
        val elapsed = if (playing) (SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed else 0f
        progress.fraction = if (durationMs > 0) (state.position + elapsed) / durationMs else 0f
        return playing
    }

    // With no session to talk to, a media key reaches the app that played last, as a headset button would.
    private fun mediaKey(keyCode: Int) {
        val audio = dashboard.context.getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun showLastTrack() {
        val track = lastTrack
        title.text = track?.title?.ifEmpty { null } ?: "Nothing playing"
        artist.text = track?.artist.orEmpty()
        if (track?.art != null) art.setImageBitmap(track.art) else art.setImageDrawable(placeholderArt)
        playPause.text = PLAY
    }

    private class Track(val title: String, val artist: String, val art: Bitmap?)

    private fun isPlaying(controller: MediaController) = controller.playbackState?.state == PlaybackState.STATE_PLAYING

    private fun control(glyph: String, onClick: () -> Unit) = dashboard.text(glyph, 22f).apply {
        setPadding(0, dashboard.dp(4), dashboard.dp(18), 0)
        setOnClickListener { onClick() }
    }

    private companion object {
        // Process-wide, so the card keeps the last track after the app's session ends or the desktop is recreated.
        var lastTrack: Track? = null
        val PREVIOUS = String(Character.toChars(0xF04AE))
        val NEXT = String(Character.toChars(0xF04AD))
        val PLAY = String(Character.toChars(0xF040A))
        val PAUSE = String(Character.toChars(0xF03E4))
    }
}

class TodayCard(private val dashboard: DesktopDashboard) {
    private val card = dashboard.card("today")
    private val lines = LinearLayout(dashboard.context).apply { orientation = LinearLayout.VERTICAL }
    // Built once and re-added: it decodes the sheet, and the card is rebuilt every minute.
    private val emptyArt by lazy {
        PixelAnimation(dashboard.context, R.drawable.empty_today, intArrayOf(140, 120, 120, 140, 140, 120, 120, 140), scale = 8)
    }

    init {
        card.addView(lines, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        dashboard.place(card, right = 0.015f, top = 0.21f, bottom = 0.09f, width = 0.24f)
    }

    fun show(agenda: List<Agenda.Line>?) {
        lines.removeAllViews()
        lines.gravity = if (agenda.isNullOrEmpty()) Gravity.CENTER else Gravity.TOP
        when {
            agenda == null -> lines.addView(dashboard.text("Calendar access needed", 15f, ReyCastColors.OVERLAY0))
            agenda.isEmpty() -> {
                lines.addView(emptyArt, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dashboard.dp(12)
                })
                lines.addView(dashboard.text("Nothing today", 15f, ReyCastColors.OVERLAY0).apply { gravity = Gravity.CENTER },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            }
            else -> agenda.forEach { lines.addView(line(it)) }
        }
    }

    private fun line(line: Agenda.Line) = LinearLayout(dashboard.context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dashboard.dp(4), 0, dashboard.dp(4))
        addView(android.view.View(context).apply { setBackgroundColor(line.event.color or 0xFF000000.toInt()) },
            LinearLayout.LayoutParams(dashboard.dp(3), LinearLayout.LayoutParams.MATCH_PARENT).apply { marginEnd = dashboard.dp(10) })
        val timeColor = if (line.event.allDay) ReyCastColors.OVERLAY0 else ReyCastColors.BLUE
        addView(dashboard.text(line.time, 15f, timeColor).apply {
            setPadding(0, 0, dashboard.dp(10), 0)
            if (line.past) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        })
        addView(dashboard.text(line.event.title, 15f).apply {
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            if (line.past) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (line.past) alpha = 0.55f
        setOnClickListener { open(line.event.id) }
    }

    private fun open(eventId: Long) {
        val intent = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            dashboard.context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w("ReyCast", "no app to open calendar event $eventId")
        }
    }
}
