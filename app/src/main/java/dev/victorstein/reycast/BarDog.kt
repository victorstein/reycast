package dev.victorstein.reycast

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import dev.victorstein.reycast.core.DogWalker

/** A pixel-art dog wandering the strip under the camera notch; animates only while visible. */
class BarDog(context: Context) : View(context) {
    private val sheet = BitmapFactory.decodeResource(context.resources, R.drawable.bar_dog, BitmapFactory.Options().apply { inScaled = false })
    private val frameWidth = sheet.width / FRAMES
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val source = Rect()
    private val target = Rect()
    private var dog: DogWalker? = null
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            dog?.step()
            invalidate()
            postDelayed(this, TICK_MS)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val roam = w / SCALE - frameWidth
        dog = if (roam > 0) DogWalker(minX = 0f, maxX = roam.toFloat()) else null
    }

    override fun onDraw(canvas: Canvas) {
        val dog = dog ?: return
        source.set(dog.frame * frameWidth, 0, (dog.frame + 1) * frameWidth, sheet.height)
        val left = Math.round(dog.x) * SCALE
        val top = height - sheet.height * SCALE
        target.set(left, top, left + frameWidth * SCALE, top + sheet.height * SCALE)
        canvas.save()
        // The sprite faces right; mirror it around its own centre when walking left.
        if (!dog.facingRight) canvas.scale(-1f, 1f, target.exactCenterX(), target.exactCenterY())
        canvas.drawBitmap(sheet, source, target, paint)
        canvas.restore()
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
        const val FRAMES = 8
        const val SCALE = 2
        const val TICK_MS = 100L
    }
}
