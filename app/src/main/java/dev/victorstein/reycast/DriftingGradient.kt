package dev.victorstein.reycast

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator

/** A Catppuccin gradient, darkened toward base so text stays readable, drifting sideways in a loop. */
class DriftingGradient(strength: Float = 1f) : Drawable() {
    private val paint = Paint().apply { alpha = (strength * 255).toInt() }
    private val shift = Matrix()
    private var offset = 0f
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = PERIOD_MS
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            offset = it.animatedValue as Float
            invalidateSelf()
        }
    }

    fun setRunning(running: Boolean) {
        if (running && !animator.isStarted) animator.start() else if (!running) animator.cancel()
    }

    override fun onBoundsChange(bounds: Rect) {
        // Twice as wide as the bar and repeating, so sliding by one width loops without a seam.
        paint.shader = LinearGradient(0f, 0f, bounds.width().toFloat(), 0f, COLORS, null, Shader.TileMode.REPEAT)
    }

    override fun draw(canvas: Canvas) {
        shift.setTranslate(offset * bounds.width(), 0f)
        paint.shader?.setLocalMatrix(shift)
        canvas.drawRect(bounds, paint)
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        const val PERIOD_MS = 20_000L
        const val TINT = 0.4f

        fun toward(color: Int, base: Int, amount: Float): Int {
            fun channel(shift: Int) = (((color shr shift) and 0xFF) * amount + ((base shr shift) and 0xFF) * (1 - amount)).toInt()
            return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
        }

        val COLORS = intArrayOf(
            ReyCastColors.MAUVE, ReyCastColors.BLUE, ReyCastColors.SAPPHIRE, 0xFFF5C2E7.toInt(), ReyCastColors.MAUVE,
        ).map { toward(it, ReyCastColors.BASE, TINT) }.toIntArray()
    }
}
