package dev.victorstein.reycast

import android.content.Context
import android.media.session.MediaController
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import dev.victorstein.reycast.android.SystemStats
import dev.victorstein.reycast.android.WeatherFetcher
import dev.victorstein.reycast.core.Agenda
import dev.victorstein.reycast.core.DeviceState
import dev.victorstein.reycast.core.Greeting
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The desktop's widgets, laid out as the approved "Centre stage" mockup by fractions of the screen. */
class DesktopDashboard(context: Context) : FrameLayout(context) {
    private class Placement(val left: Float?, val top: Float?, val right: Float?, val bottom: Float?, val width: Float)

    private val placements = LinkedHashMap<View, Placement>()
    private val hiddenCards = HashSet<View>()
    val sideCards = mutableListOf<View>()

    private val greeting = centreText()
    private val clock = centreText()
    private val date = centreText()
    private val centre = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        addView(greeting)
        addView(clock)
        addView(date)
    }

    init {
        addView(centre, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL))
    }

    private val systemCard = SystemCard(this)
    private val aboutCard = AboutCard(this)
    private val weatherCard = WeatherCard(this)
    private val calendarCard = CalendarCard(this)
    private val focusCard = FocusCard(this)
    private val mediaCard = MediaCard(this)
    private val todayCard = TodayCard(this)

    fun showToday(lines: List<Agenda.Line>?) = todayCard.show(lines)

    fun showMedia(controller: MediaController?) = mediaCard.show(controller)

    fun tickMedia(): Boolean = mediaCard.tickProgress()

    fun showFocus() = focusCard.show()

    fun showWeather(reading: WeatherFetcher.Reading?, stale: Boolean) = weatherCard.show(reading, stale)

    fun showWeatherLabel(label: String) = weatherCard.setLabel(label)

    fun showNoWeatherLocation() = weatherCard.showNoLocation()

    fun showDevice(state: DeviceState) = systemCard.showDevice(state)

    fun showSystem(s: SystemStats.Snapshot) {
        systemCard.showSystem(s)
        aboutCard.showSystem(s)
    }

    fun tick() {
        val now = LocalDateTime.now()
        greeting.text = Greeting.forHour(now.hour)
        clock.text = now.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
        date.text = now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault()))
        calendarCard.show(now.toLocalDate())
    }

    /** A styled card with its label; the caller adds the body views to it, then [place]s it. */
    fun card(label: String): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(ReyCastColors.CARD_FILL)
            setStroke(dp(1), ReyCastColors.SURFACE0)
        }
        val padding = dp(14)
        setPadding(padding, padding, padding, padding)
        addView(text(label.uppercase(Locale.getDefault()), 12.5f, ReyCastColors.OVERLAY0).apply {
            letterSpacing = 0.08f
            setPadding(0, 0, 0, dp(6))
        })
        this@DesktopDashboard.addView(this)
        sideCards += this
    }

    fun place(card: View, left: Float? = null, top: Float? = null, right: Float? = null, bottom: Float? = null, width: Float) {
        placements[card] = Placement(left, top, right, bottom, width)
        laidOutWidth = 0
        requestLayout()
    }

    /** For cards with nothing to show, such as Now playing without a media session. */
    fun showCard(card: View, shown: Boolean) {
        if (shown) hiddenCards -= card else hiddenCards += card
        updateVisibility(card)
    }

    fun text(value: String, sizeSp: Float, color: Int = ReyCastColors.TEXT) = TextView(context).apply {
        text = value
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        typeface = ReyCastFont.get(context)
    }

    fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private var laidOutWidth = 0
    private var laidOutHeight = 0

    // Sizes and margins are set here, before children measure: changes made in onSizeChanged
    // request a layout during layout, which Android drops.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        if (w != laidOutWidth || h != laidOutHeight) {
            laidOutWidth = w
            laidOutHeight = h
            clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, w * 0.08f)
            greeting.setTextSize(TypedValue.COMPLEX_UNIT_PX, w * 0.013f)
            date.setTextSize(TypedValue.COMPLEX_UNIT_PX, w * 0.014f)
            (centre.layoutParams as LayoutParams).topMargin = (h * 0.09f).toInt()
            placements.keys.forEach { applyPlacement(it, w, h) }
            sideCards.forEach(::updateVisibility)
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun applyPlacement(card: View, w: Int, h: Int) {
        val p = placements.getValue(card)
        val horizontal = if (p.right != null) Gravity.END else Gravity.START
        val vertical = if (p.bottom != null && p.top == null) Gravity.BOTTOM else Gravity.TOP
        val params = card.layoutParams as LayoutParams
        params.width = (w * p.width).toInt()
        params.height = if (p.top != null && p.bottom != null) (h * (1 - p.top - p.bottom)).toInt() else LayoutParams.WRAP_CONTENT
        params.gravity = horizontal or vertical
        params.leftMargin = p.left?.let { (w * it).toInt() } ?: 0
        params.rightMargin = p.right?.let { (w * it).toInt() } ?: 0
        params.topMargin = p.top?.let { (h * it).toInt() } ?: 0
        params.bottomMargin = p.bottom?.let { (h * it).toInt() } ?: 0
    }

    // Portrait (the tablet's home outside DeX) keeps only the centre group; the side cards would crowd.
    private fun updateVisibility(card: View) {
        val portrait = laidOutHeight > laidOutWidth
        card.visibility = if (portrait || card in hiddenCards) View.GONE else View.VISIBLE
    }

    private fun centreText() = TextView(context).apply {
        setTextColor(ReyCastColors.TEXT)
        typeface = ReyCastFont.get(context)
        gravity = Gravity.CENTER_HORIZONTAL
        setShadowLayer(dp(12).toFloat(), 0f, 0f, 0x99000000.toInt())
    }
}
