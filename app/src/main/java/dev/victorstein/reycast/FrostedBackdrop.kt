package dev.victorstein.reycast

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.View

/**
 * Frosted glass behind a panel: a blurred screenshot of what was on screen when it opened, drawn at the
 * panel's position. One UI doesn't support Android's window blur, so this stands in for it; it is a
 * snapshot, so it doesn't follow things moving behind the panel.
 */
class FrostedBackdrop(private val host: View) : Drawable() {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { alpha = 0 }
    private val location = IntArray(2)
    private var blurred: Bitmap? = null
    private var screenWidth = 1
    private var screenHeight = 1

    /** Shows an already blurred, scaled-down screenshot of a [screenWidth]×[screenHeight] screen, fading in. */
    fun show(blurred: Bitmap, screenWidth: Int, screenHeight: Int) {
        this.screenWidth = screenWidth
        this.screenHeight = screenHeight
        this.blurred = blurred
        ValueAnimator.ofInt(0, 255).apply {
            duration = FADE_MS
            addUpdateListener {
                paint.alpha = it.animatedValue as Int
                invalidateSelf()
                host.invalidate()
            }
            start()
        }
    }

    override fun draw(canvas: Canvas) {
        val image = blurred ?: return
        host.getLocationOnScreen(location)
        canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(-location[0].toFloat(), -location[1].toFloat())
        canvas.scale(screenWidth.toFloat() / image.width, screenHeight.toFloat() / image.height)
        canvas.drawBitmap(image, 0f, 0f, paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    companion object {
        private const val FADE_MS = 150L
        const val HALVINGS = 5

        // Halving with bilinear filtering averages 2×2 blocks each time; five halvings make a smooth,
        // cheap blur, and drawing the small image stretched back up with filtering softens it further.
        fun blur(screenshot: Bitmap, halvings: Int = HALVINGS): Bitmap {
            var image = screenshot.copy(Bitmap.Config.ARGB_8888, false)
            repeat(halvings) {
                val next = Bitmap.createScaledBitmap(image, maxOf(1, image.width / 2), maxOf(1, image.height / 2), true)
                image.recycle()
                image = next
            }
            return image
        }
    }
}
