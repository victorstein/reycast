package dev.victorstein.reycast

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.TextView
import dev.victorstein.reycast.core.BarGlyphs
import dev.victorstein.reycast.core.ClockPlacement
import dev.victorstein.reycast.core.DeviceState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Omarchy's Waybar, reduced to what ReyCast has: a mark that opens the launcher, the clock, device status. */
class DesktopBar(context: Context) : FrameLayout(context) {
    private val padding = dp(15)
    private val mark = label(Gravity.START).apply {
        text = BarGlyphs.MARK
        // Otherwise it is the desktop's only focusable view and wears the keyboard-focus highlight.
        isFocusable = false
        setOnClickListener {
            ReyCastOverlay.toggle(context.applicationContext, SystemClock.uptimeMillis(), display)
        }
    }
    private val day = label(Gravity.START).apply { frost() }
    private val time = label(Gravity.START).apply { frost() }
    private val status = label(Gravity.END)
    private val dogs = BarDogs(context)
    // Faint, so the frosted wallpaper carries the bar with just a hint of colour drifting over it.
    private val gradient = DriftingGradient(strength = 0.35f)
    private val frost = FrostedBackdrop(this)
    private var cutout: Rect? = null

    init {
        background = LayerDrawable(arrayOf(ColorDrawable(ReyCastColors.BASE), frost, gradient))
        // First, so the dogs walk behind the text and icons.
        addView(dogs, LayoutParams(0, 0, Gravity.START or Gravity.BOTTOM))
        addView(mark)
        addView(day)
        addView(time)
        addView(status)
        addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) post { placeClock(cutout) }
        }
    }

    fun show(state: DeviceState) {
        status.text = BarGlyphs.status(state)
    }

    fun tickClock() {
        // A new format each tick, so a time-zone or locale change shows up; a home activity lives for days.
        val now = Date()
        day.text = SimpleDateFormat("EEEE", Locale.getDefault()).format(now)
        time.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        placeClock(cutout)
    }

    fun placeClock(cutout: Rect?) {
        this.cutout = cutout
        if (width == 0) return
        day.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
        val split = ClockPlacement.split(width, day.measuredWidth, cutout?.left, cutout?.right, gap = dp(CLOCK_GAP_DP))
        moveTo(day, split.dayLeft)
        moveTo(time, split.timeLeft)
        // From after the mark to just before the icons; they pass behind the day and time capsules.
        status.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
        time.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
        val dogsLeft = mark.measuredWidth + dp(DOGS_MARGIN_DP)
        val dogsWidth = width - status.measuredWidth - dp(DOGS_MARGIN_DP) - dogsLeft
        // The capsules' glass in the dogs' coordinates: the dogs' view is the bar's bottom half.
        val top = dp(GLASS_INSET_DP) - height / 2
        val bottom = height - dp(GLASS_INSET_DP) - height / 2
        dogs.hideBehind(listOf(
            Rect(split.dayLeft - dogsLeft, top, split.dayLeft + day.measuredWidth - dogsLeft, bottom),
            Rect(split.timeLeft - dogsLeft, top, split.timeLeft + time.measuredWidth - dogsLeft, bottom),
        ))
        val params = dogs.layoutParams as LayoutParams
        if (params.leftMargin != dogsLeft || params.width != dogsWidth || params.height != height / 2) {
            dogs.layoutParams = params.apply {
                leftMargin = dogsLeft
                width = dogsWidth
                height = this@DesktopBar.height / 2
            }
        }
    }

    /** A blurred screenshot of the screen with the bar hidden: the wallpaper's top strip, frosted. */
    fun showFrost(blurred: Bitmap, screenWidth: Int, screenHeight: Int) = frost.show(blurred, screenWidth, screenHeight)

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        gradient.setRunning(isVisible)
    }

    private fun moveTo(view: TextView, left: Int) {
        val params = view.layoutParams as LayoutParams
        if (params.leftMargin != left) view.layoutParams = params.apply { leftMargin = left }
    }

    private fun label(gravity: Int) = TextView(context).apply {
        setTextColor(ReyCastColors.TEXT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        typeface = ReyCastFont.get(context)
        setPadding(padding, 0, padding, 0)
        this.gravity = Gravity.CENTER_VERTICAL
        layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, gravity)
    }

    // A glass capsule: a light see-through tint with a faint bright edge, inset from the bar's top and
    // bottom. The gradient behind is smooth already, so tint and edge read as frosted without a blur.
    private fun TextView.frost() {
        val glass = GradientDrawable().apply {
            setColor(GLASS_FILL)
            setStroke(dp(1), GLASS_EDGE)
        }
        background = InsetDrawable(glass, 0, dp(GLASS_INSET_DP), 0, dp(GLASS_INSET_DP))
        setPadding(dp(GLASS_PADDING_DP), 0, dp(GLASS_PADDING_DP), 0)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val HEIGHT_DP = 26
        private const val CLOCK_GAP_DP = 44
        private const val DOGS_MARGIN_DP = 8
        private const val GLASS_FILL = 0x26FFFFFF
        private const val GLASS_EDGE = 0x47FFFFFF
        private const val GLASS_INSET_DP = 5
        private const val GLASS_PADDING_DP = 12
    }
}
