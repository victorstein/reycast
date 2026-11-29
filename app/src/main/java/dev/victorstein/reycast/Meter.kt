package dev.victorstein.reycast

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/** A thin horizontal bar: a surface0 track filled to [fraction] in [color]. */
class Meter(context: Context, color: Int) : View(context) {
    private val track = Paint().apply { this.color = ReyCastColors.SURFACE0 }
    private val fill = Paint().apply { this.color = color }

    var fraction = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), track)
        canvas.drawRect(0f, 0f, width * fraction, height.toFloat(), fill)
    }
}
