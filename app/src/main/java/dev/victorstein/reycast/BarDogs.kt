package dev.victorstein.reycast

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import dev.victorstein.reycast.core.DogWalker

/**
 * The user's dogs (a golden cocker, a white-and-orange cocker and a beagle) wandering the bottom half of
 * the bar, each on its own. The sheet holds frames side by side, each frame the three dogs side by side.
 */
class BarDogs(context: Context) : View(context) {
    private val sheet = BitmapFactory.decodeResource(context.resources, R.drawable.bar_dogs, BitmapFactory.Options().apply { inScaled = false })
    private val frameWidth = sheet.width / FRAMES
    private val dogWidth = frameWidth / DOGS
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val source = Rect()
    private val target = Rect()
    private var dogs: List<DogWalker> = emptyList()
    private var running = false
    private val hidingSpots = mutableListOf<Rect>()

    /** Areas (in this view's coordinates) the dogs pass behind, such as the day and time capsules. */
    fun hideBehind(spots: List<Rect>) {
        hidingSpots.clear()
        hidingSpots += spots
        invalidate()
    }

    private val tick = object : Runnable {
        override fun run() {
            dogs.forEach { it.step() }
            invalidate()
            postDelayed(this, TICK_MS)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val roam = w / SCALE - dogWidth
        dogs = if (roam > 0) List(DOGS) { DogWalker(minX = 0f, maxX = roam.toFloat()) } else emptyList()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        hidingSpots.forEach { canvas.clipOutRect(it) }
        dogs.forEachIndexed { breed, dog ->
            val sourceLeft = dog.frame * frameWidth + breed * dogWidth
            source.set(sourceLeft, 0, sourceLeft + dogWidth, sheet.height)
            val left = Math.round(dog.x) * SCALE
            val top = height - sheet.height * SCALE
            target.set(left, top, left + dogWidth * SCALE, top + sheet.height * SCALE)
            canvas.save()
            // The sprites face right; mirror one around its own centre when it walks left.
            if (!dog.facingRight) canvas.scale(-1f, 1f, target.exactCenterX(), target.exactCenterY())
            canvas.drawBitmap(sheet, source, target, paint)
            canvas.restore()
        }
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
        const val DOGS = 3
        const val SCALE = 2
        const val TICK_MS = 100L
    }
}
