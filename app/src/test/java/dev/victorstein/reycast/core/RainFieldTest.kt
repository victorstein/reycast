package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RainFieldTest {
    private fun field() = RainField(width = 370, height = 231, dropCount = 220, random = Random(7))

    @Test
    fun keepsItsDropCount() {
        val f = field()
        repeat(300) { f.step() }
        assertEquals(220, f.drops.size)
    }

    @Test
    fun eachDropEitherFallsWithTheSlantOrRestartsAboveTheTop() {
        val f = field()
        repeat(50) { f.step() }
        val before = f.drops.map { Triple(it.x, it.y, it.speed) }
        f.step()
        f.drops.forEachIndexed { i, d ->
            val (x, y, speed) = before[i]
            val fell = d.y == y + speed && (d.x == x + RainField.SLANT * speed || d.x == x + RainField.SLANT * speed - f.width)
            assertTrue("drop $i neither fell nor restarted", fell || d.y < 0)
        }
    }

    @Test
    fun dropsStayInsideTheField() {
        val f = field()
        repeat(1000) {
            f.step()
            f.drops.forEach {
                assertTrue(it.x >= 0 && it.x < f.width)
                assertTrue(it.y <= f.height)
            }
        }
    }

    @Test
    fun splashesOnlyLandOnTheLowerPartAndFade() {
        val f = field()
        var seen = 0
        repeat(1000) {
            f.step()
            f.splashes.forEach {
                assertTrue("splash at ${it.y}", it.y >= f.height * RainField.SPLASH_FROM)
                assertTrue(it.age <= RainField.SPLASH_LIFE)
            }
            seen += f.splashes.size
        }
        assertTrue(seen > 0)
    }

    @Test
    fun theBottomOfTheScreenGetsItsShareOfRain() {
        val f = field()
        repeat(200) { f.step() }
        var inBottomTenth = 0
        repeat(500) {
            f.step()
            inBottomTenth += f.drops.count { it.y >= f.height * 0.9f }
        }
        val share = inBottomTenth / (500f * f.drops.size)
        assertTrue("bottom tenth holds ${"%.3f".format(share)} of the drops", share >= 0.04f)
    }
}
