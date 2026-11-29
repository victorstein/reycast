package dev.victorstein.reycast.core

import kotlin.math.ceil
import kotlin.math.sqrt
import kotlin.random.Random

/** Pixel-grid rain for the desktop: slanted drops that restart at the top, splashing on the lower part. */
class RainField(val width: Int, val height: Int, dropCount: Int, private val random: Random = Random.Default) {
    class Drop(var x: Float, var y: Float, val speed: Float, val length: Int, val shade: Int, val alpha: Float, var landAt: Float)
    class Splash(val x: Int, val y: Int, var age: Int = 0)

    val drops: List<Drop> = List(dropCount) {
        Drop(
            x = random.nextFloat() * width,
            y = random.nextFloat() * height,
            speed = SPEED * (0.7f + random.nextFloat() * 0.6f),
            length = 2 + random.nextInt(3),
            shade = random.nextInt(SHADES),
            alpha = 0.35f + random.nextFloat() * 0.35f,
            landAt = landingRow(),
        )
    }
    val splashes = mutableListOf<Splash>()

    fun step() {
        splashes.forEach { it.age++ }
        splashes.removeAll { it.age > SPLASH_LIFE }
        for (drop in drops) {
            drop.y += drop.speed
            drop.x += SLANT * drop.speed
            if (drop.x >= width) drop.x -= width
            if (drop.y < drop.landAt) continue
            splashes += Splash(drop.x.toInt(), minOf(ceil(drop.landAt).toInt(), height - 1))
            drop.y = -5f - random.nextFloat() * 20f
            drop.x = random.nextFloat() * width
            drop.landAt = landingRow()
        }
    }

    // Each drop lands at its own row in the lower part, biased toward the bottom (square root), so the
    // rain visibly reaches the bottom edge instead of thinning out above it.
    private fun landingRow() = height * (SPLASH_FROM + sqrt(random.nextFloat()) * (1 - SPLASH_FROM))

    companion object {
        const val SLANT = 0.25f
        const val SPEED = 3.2f
        const val SHADES = 4
        /** Splashes land below this fraction of the height: the street, in a typical street scene. */
        const val SPLASH_FROM = 0.8f
        const val SPLASH_LIFE = 5
    }
}
