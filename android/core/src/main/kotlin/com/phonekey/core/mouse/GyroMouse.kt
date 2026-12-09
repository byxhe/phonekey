package com.phonekey.core.mouse

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign

/**
 * An "air mouse": turns gyroscope rates into pointer movement for a phone held screen up with its
 * top pointing forward. Turning the hand left or right (around the screen's normal, z) moves the
 * pointer sideways; tilting the top up or down (around x) moves it up and down.
 *
 * Phone sensors can't follow a phone slid across a desk (accelerometers drift within a second and
 * a camera lying on the desk can't focus), so rotation is what drives the pointer.
 */
class GyroMouse(var sensitivity: Float = 1f) {
    private var biasX = 0f
    private var biasZ = 0f

    /** Pointer movement in mouse counts for rates in rad/s held for [dt] seconds. */
    fun update(rateX: Float, rateZ: Float, dt: Float): Pair<Float, Float> {
        val x = rateX - biasX
        val z = rateZ - biasZ
        // Readings this small while "still" are sensor bias: follow it slowly so it never moves the pointer.
        if (abs(x) < DEAD_ZONE) biasX += x * BIAS_LEARNING
        if (abs(z) < DEAD_ZONE) biasZ += z * BIAS_LEARNING
        val sideways = deadZone(z)
        val vertical = deadZone(x)
        val speed = hypot(sideways, vertical)
        val gain = COUNTS_PER_RADIAN * sensitivity * (0.5f + minOf(speed, 3f) * 0.8f) * dt
        // + 0f turns -0.0 into 0.0 when there's no movement.
        return -sideways * gain + 0f to -vertical * gain + 0f
    }

    private fun deadZone(v: Float) = if (abs(v) < DEAD_ZONE) 0f else v - sign(v) * DEAD_ZONE

    private companion object {
        /** rad/s below which the hand counts as still. */
        const val DEAD_ZONE = 0.03f
        const val BIAS_LEARNING = 0.02f
        const val COUNTS_PER_RADIAN = 900f
    }
}
