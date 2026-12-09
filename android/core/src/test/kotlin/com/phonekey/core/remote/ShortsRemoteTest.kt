package com.phonekey.core.remote

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShortsRemoteTest {
    private fun ByteArray.dy() = this[2].toInt()
    private fun ByteArray.buttons() = this[0].toInt()

    @Test
    fun nextDragsUpWithTheButtonDownThenComesBack() {
        val reports = ShortsRemote.swipe(next = true)
        assertEquals(1, reports.first().buttons())
        val held = reports.takeWhile { it.buttons() == 1 }
        assertTrue(held.sumOf { it.dy() } < -200, "drags up")
        // The way back has the same steps, so it's accelerated the same.
        val back = reports.drop(held.size + 1)
        assertEquals(held.drop(1).map { -it.dy() }, back.map { it.dy() })
        // Released, then the pointer returns to where it was.
        assertEquals(0, reports.sumOf { it.dy() })
        assertEquals(0, reports.last().buttons())
    }

    @Test
    fun previousDragsDown() {
        val held = ShortsRemote.swipe(next = false).takeWhile { it.buttons() == 1 }
        assertTrue(held.sumOf { it.dy() } > 200)
    }
}
