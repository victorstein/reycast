package dev.victorstein.reycast

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import dev.victorstein.reycast.core.RainField

/** Pixel-art rain over the wallpaper, under the dashboard. Animates only while visible on screen. */
class RainView(context: Context) : View(context) {
    private val cell = CELL_PX
    private val shades = intArrayOf(ReyCastColors.BLUE, ReyCastColors.LAVENDER, ReyCastColors.SAPPHIRE, ReyCastColors.SKY)
    private val paint = Paint()
    private var field: RainField? = null
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            field?.step()
            invalidate()
            postDelayed(this, FRAME_MS)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val gridWidth = w / cell
        val gridHeight = h / cell
        // Sketch B's density: 220 drops on a 370×231 grid.
        val drops = (DROPS_PER_REFERENCE_GRID * gridWidth * gridHeight / (370f * 231f)).toInt()
        field = RainField(gridWidth, gridHeight, drops)
    }

    override fun onDraw(canvas: Canvas) {
        val field = field ?: return
        for (drop in field.drops) {
            paint.color = shades[drop.shade]
            paint.alpha = (drop.alpha * 255).toInt()
            for (i in 0 until drop.length) {
                cellAt(canvas, drop.x - RainField.SLANT * i, drop.y - i)
            }
        }
        paint.color = ReyCastColors.LAVENDER
        for (splash in field.splashes) {
            paint.alpha = ((0.55f - splash.age * 0.12f).coerceAtLeast(0f) * 255).toInt()
            val spread = if (splash.age < 3) 1 else 2
            val lift = if (splash.age < 3) 0 else 1
            cellAt(canvas, (splash.x - spread).toFloat(), (splash.y - lift).toFloat())
            cellAt(canvas, (splash.x + spread).toFloat(), (splash.y - lift).toFloat())
        }
    }

    private fun cellAt(canvas: Canvas, x: Float, y: Float) {
        val left = Math.round(x) * cell.toFloat()
        val top = Math.round(y) * cell.toFloat()
        canvas.drawRect(left, top, left + cell, top + cell, paint)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible == running) return
        running = isVisible
        removeCallbacks(tick)
        if (isVisible) post(tick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        running = false
        super.onDetachedFromWindow()
    }

    private companion object {
        const val CELL_PX = 8
        const val FRAME_MS = 50L
        const val DROPS_PER_REFERENCE_GRID = 220f
    }
}
