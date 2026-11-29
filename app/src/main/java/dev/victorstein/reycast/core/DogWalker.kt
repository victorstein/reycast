package dev.victorstein.reycast.core

import kotlin.random.Random

/**
 * The bar dog's wandering, one [step] per 100 ms tick: it trots between [minX] and [maxX] (sprite
 * pixels), turning at the edges, and now and then sits and wags or lies down for a nap.
 * [frame] indexes the sprite sheet: walk 0–3, sit 4–5, nap 6–7.
 */
class DogWalker(private val minX: Float, private val maxX: Float, private val random: Random = Random.Default) {
    enum class Pose { Walk, Sit, Nap }

    var x = minX + random.nextFloat() * (maxX - minX)
        private set
    var facingRight = random.nextBoolean()
        private set
    var pose = Pose.Walk
        private set
    var frame = 0
        private set
    private var ticksInPose = 0
    private var poseLength = 0

    fun step() {
        ticksInPose++
        when (pose) {
            Pose.Walk -> walk()
            Pose.Sit -> if (ticksInPose >= poseLength) {
                if (random.nextFloat() < NAP_CHANCE) rest(Pose.Nap, NAP_TICKS) else startWalking()
            }
            Pose.Nap -> if (ticksInPose >= poseLength) startWalking()
        }
        frame = when (pose) {
            Pose.Walk -> ticksInPose % 4
            Pose.Sit -> 4 + (ticksInPose / 2) % 2
            Pose.Nap -> 6 + (ticksInPose / 8) % 2
        }
    }

    private fun walk() {
        if (random.nextFloat() < SIT_CHANCE) {
            rest(Pose.Sit, SIT_TICKS)
            return
        }
        x += if (facingRight) SPEED else -SPEED
        if (x >= maxX) {
            x = maxX
            facingRight = false
        } else if (x <= minX) {
            x = minX
            facingRight = true
        }
    }

    private fun rest(next: Pose, ticks: IntRange) {
        pose = next
        ticksInPose = 0
        poseLength = ticks.random(random)
    }

    private fun startWalking() {
        pose = Pose.Walk
        ticksInPose = 0
        facingRight = random.nextBoolean()
    }

    companion object {
        /** Sprite pixels per tick. */
        const val SPEED = 1f
        private const val SIT_CHANCE = 1f / 120
        private const val NAP_CHANCE = 0.3f
        private val SIT_TICKS = 30..60
        private val NAP_TICKS = 80..160
    }
}
