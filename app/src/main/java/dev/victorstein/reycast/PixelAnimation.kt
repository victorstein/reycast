package dev.victorstein.reycast

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View

/**
 * Loops a horizontal sprite sheet (frames side by side, as Aseprite exports it), scaled by a whole number
 * with no smoothing so the pixels stay crisp. Runs only while the view is actually visible on screen.
 */
class PixelAnimation(
    context: Context,
    sheetRes: Int,
    private val frameDurationsMs: IntArray,
    private val scale: Int,
) : View(context) {
    private val sheet = BitmapFactory.decodeResource(context.resources, sheetRes, BitmapFactory.Options().apply { inScaled = false })
    private val frameWidth = sheet.width / frameDurationsMs.size
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val source = Rect()
    private val target = Rect()
    private var frame = 0
    private var running = false

    private val advance = object : Runnable {
        override fun run() {
            frame = (frame + 1) % frameDurationsMs.size
            invalidate()
            postDelayed(this, frameDurationsMs[frame].toLong())
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(frameWidth * scale, sheet.height * scale)
    }

    override fun onDraw(canvas: Canvas) {
        source.set(frame * frameWidth, 0, (frame + 1) * frameWidth, sheet.height)
        target.set(0, 0, frameWidth * scale, sheet.height * scale)
        canvas.drawBitmap(sheet, source, target, paint)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible == running) return
        running = isVisible
        removeCallbacks(advance)
        if (isVisible) postDelayed(advance, frameDurationsMs[frame].toLong())
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(advance)
        running = false
        super.onDetachedFromWindow()
    }
}
