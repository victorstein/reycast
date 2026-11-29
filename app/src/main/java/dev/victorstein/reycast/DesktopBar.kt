package dev.victorstein.reycast

import android.content.Context
import android.graphics.Rect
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
    private val padding = dp(13)
    private val mark = label(Gravity.START).apply {
        text = BarGlyphs.MARK
        // Otherwise it is the desktop's only focusable view and wears the keyboard-focus highlight.
        isFocusable = false
        setOnClickListener {
            ReyCastOverlay.toggle(context.applicationContext, SystemClock.uptimeMillis(), display)
        }
    }
    private val clock = label(Gravity.START)
    private val status = label(Gravity.END)
    private var cutout: Rect? = null

    init {
        setBackgroundColor(ReyCastColors.BASE)
        addView(mark)
        addView(clock)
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
        clock.text = SimpleDateFormat("EEEE HH:mm", Locale.getDefault()).format(Date())
        placeClock(cutout)
    }

    fun placeClock(cutout: Rect?) {
        this.cutout = cutout
        if (width == 0) return
        clock.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
        val left = ClockPlacement.left(width, clock.measuredWidth, cutout?.left, cutout?.right, gap = dp(8))
        val params = clock.layoutParams as LayoutParams
        if (params.leftMargin != left) clock.layoutParams = params.apply { leftMargin = left }
    }

    private fun label(gravity: Int) = TextView(context).apply {
        setTextColor(ReyCastColors.TEXT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = ReyCastFont.get(context)
        setPadding(padding, 0, padding, 0)
        this.gravity = Gravity.CENTER_VERTICAL
        layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, gravity)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val HEIGHT_DP = 26
    }
}
