package com.phonekey.core.mouse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GyroMouseTest {
    @Test
    fun stillHandDoesNotMove() {
        val m = GyroMouse()
        repeat(100) {
            val (dx, dy) = m.update(0.01f * (if (it % 2 == 0) 1 else -1), 0.015f, 0.01f)
            assertEquals(0f, dx)
            assertEquals(0f, dy)
        }
    }

    @Test
    fun turningLeftMovesLeftAndTiltingUpMovesUp() {
        val m = GyroMouse()
        val (dx, _) = m.update(0f, 1f, 0.02f)
        assertTrue(dx < 0, "dx=$dx")
        val (_, dy) = m.update(1f, 0f, 0.02f)
        assertTrue(dy < 0, "dy=$dy")
    }

    @Test
    fun fasterTurnsGoFurtherPerRadian() {
        val slow = GyroMouse().update(0f, 0.5f, 0.1f).first // 0.05 rad
        val fast = GyroMouse().update(0f, 2.5f, 0.02f).first // 0.05 rad
        assertTrue(abs(fast) > abs(slow))
    }

    private fun abs(v: Float) = kotlin.math.abs(v)
}
