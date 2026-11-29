package dev.victorstein.reycast.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DogWalkerTest {
    private fun dog(seed: Int = 3) = DogWalker(minX = 0f, maxX = 100f, random = Random(seed))

    @Test
    fun staysInsideItsStrip() {
        val d = dog()
        repeat(20_000) {
            d.step()
            assertTrue("x=${d.x}", d.x in 0f..100f)
        }
    }

    @Test
    fun turnsAroundAtTheEdges() {
        val d = dog()
        var turnedAtRight = false
        var turnedAtLeft = false
        var wasRight = d.facingRight
        repeat(20_000) {
            d.step()
            if (d.facingRight != wasRight && d.pose == DogWalker.Pose.Walk) {
                if (d.x >= 100f - DogWalker.SPEED) turnedAtRight = true
                if (d.x <= DogWalker.SPEED) turnedAtLeft = true
            }
            wasRight = d.facingRight
        }
        assertTrue(turnedAtRight)
        assertTrue(turnedAtLeft)
    }

    @Test
    fun mostlyWalksButSitsAndNapsSometimes() {
        val d = dog()
        val counts = mutableMapOf<DogWalker.Pose, Int>()
        repeat(20_000) {
            d.step()
            counts[d.pose] = (counts[d.pose] ?: 0) + 1
        }
        assertTrue(counts.getValue(DogWalker.Pose.Walk) > counts.getValue(DogWalker.Pose.Sit))
        assertTrue(counts.getValue(DogWalker.Pose.Sit) > 0)
        assertTrue(counts.getValue(DogWalker.Pose.Nap) > 0)
    }

    @Test
    fun onlyMovesWhileWalkingAndShowsThatPosesFrames() {
        val d = dog()
        repeat(20_000) {
            val before = d.x
            d.step()
            val frames = when (d.pose) {
                DogWalker.Pose.Walk -> 0..3
                DogWalker.Pose.Sit -> 4..5
                DogWalker.Pose.Nap -> 6..7
            }
            assertTrue("frame ${d.frame} for ${d.pose}", d.frame in frames)
            if (d.pose != DogWalker.Pose.Walk) assertEquals(before, d.x, 0f)
        }
    }

    @Test
    fun startsWalking() {
        val d = dog()
        assertEquals(DogWalker.Pose.Walk, d.pose)
        assertFalse(d.x < 0f)
    }
}
