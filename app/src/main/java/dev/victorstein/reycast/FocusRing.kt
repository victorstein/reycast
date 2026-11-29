package dev.victorstein.reycast

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** A circular track with a red arc for the focus time left, starting at the top. */
class FocusRing(context: Context, private val strokePx: Float) : View(context) {
    private val track = paint(ReyCastColors.SURFACE0)
    private val arc = paint(ReyCastColors.RED)
    private val bounds = RectF()

    var fraction = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        val inset = strokePx / 2
        bounds.set(inset, inset, width - inset, height - inset)
        canvas.drawOval(bounds, track)
        canvas.drawArc(bounds, -90f, 360f * fraction, false, arc)
    }

    private fun paint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = strokePx
    }
}
