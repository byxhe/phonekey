package com.phonekey.core.keyboard

import com.phonekey.core.hid.UsKeyboard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CursorSlideTest {
    private val slide = CursorSlide(startSlop = 10f, stepX = 10f, stepY = 30f)

    @Test
    fun smallMovementIsStillASpace() {
        slide.start(100f, 100f)
        assertEquals(emptyList(), slide.move(105f, 103f))
        assertFalse(slide.isSliding)
    }

    @Test
    fun slidingSendsOneArrowPerStep() {
        slide.start(100f, 100f)
        assertEquals(listOf(UsKeyboard.RIGHT), slide.move(112f, 100f))
        assertTrue(slide.isSliding)
        assertEquals(listOf(UsKeyboard.RIGHT, UsKeyboard.RIGHT), slide.move(131f, 100f))
        assertEquals(List(3) { UsKeyboard.LEFT }, slide.move(91f, 100f)) // 130 → 91: three whole steps
    }

    @Test
    fun verticalSlideMovesLines() {
        slide.start(100f, 100f)
        assertEquals(listOf(UsKeyboard.UP), slide.move(100f, 65f))
    }
}
