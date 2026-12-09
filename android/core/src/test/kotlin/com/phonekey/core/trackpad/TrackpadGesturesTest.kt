package com.phonekey.core.trackpad

import com.phonekey.core.hid.MouseReport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrackpadGesturesTest {
    private val g = TrackpadGestures(touchSlop = 10f)

    @Test
    fun tapIsLeftClick() {
        g.down(0, 100f, 100f, 0)
        assertEquals(listOf(PointerAction.Click(MouseReport.LEFT)), g.up(0, 100))
    }

    @Test
    fun slowTapIsNotAClick() {
        g.down(0, 100f, 100f, 0)
        assertEquals(emptyList(), g.up(0, 400))
    }

    @Test
    fun oneFingerMoves() {
        g.down(0, 100f, 100f, 0)
        assertEquals(listOf(PointerAction.Move(30f, -5f)), g.move(0, 130f, 95f))
        assertEquals(emptyList(), g.up(0, 100)) // moved too far to be a tap
    }

    @Test
    fun twoFingerTapIsRightClick() {
        g.down(0, 100f, 100f, 0)
        g.down(1, 200f, 100f, 10)
        assertEquals(emptyList(), g.up(1, 90))
        assertEquals(listOf(PointerAction.Click(MouseReport.RIGHT)), g.up(0, 100))
    }

    @Test
    fun threeFingerTapIsMiddleClick() {
        g.down(0, 100f, 100f, 0)
        g.down(1, 150f, 100f, 5)
        g.down(2, 200f, 100f, 10)
        g.up(0, 80)
        g.up(1, 85)
        assertEquals(listOf(PointerAction.Click(MouseReport.MIDDLE)), g.up(2, 90))
    }

    @Test
    fun twoFingerDragScrolls() {
        g.down(0, 100f, 100f, 0)
        g.down(1, 200f, 100f, 0)
        assertEquals(listOf(PointerAction.Scroll(0f, 20f)), g.move(0, 100f, 140f))
        assertEquals(listOf(PointerAction.Scroll(0f, 20f)), g.move(1, 200f, 140f))
        g.up(0, 500)
        assertEquals(emptyList(), g.up(1, 500))
    }

    @Test
    fun longPressDrags() {
        g.down(0, 100f, 100f, 0)
        assertEquals(emptyList(), g.tick(200))
        assertEquals(listOf(PointerAction.Press(MouseReport.LEFT)), g.tick(500))
        assertEquals(emptyList(), g.tick(600))
        assertEquals(listOf(PointerAction.Move(50f, 0f)), g.move(0, 150f, 100f))
        assertEquals(listOf(PointerAction.Release(MouseReport.LEFT)), g.up(0, 900))
    }

    @Test
    fun movingCancelsLongPress() {
        g.down(0, 100f, 100f, 0)
        g.move(0, 150f, 100f)
        assertEquals(emptyList(), g.tick(1000))
    }

    @Test
    fun accelerationGrowsWithSpeed() {
        assertTrue(PointerAcceleration.gain(2f, 1f) > PointerAcceleration.gain(0.1f, 1f))
    }

    @Test
    fun threeFingerSwipeSideways() {
        val g = TrackpadGestures(touchSlop = 10f)
        g.down(0, 100f, 100f, 0)
        g.down(1, 150f, 100f, 5)
        g.down(2, 200f, 100f, 10)
        val actions = (1..10).flatMap { i -> (0..2).flatMap { id -> g.move(id, 100f + id * 50 + i * 12, 100f) } }
        assertEquals(listOf(PointerAction.Swipe(1)), actions.filterIsInstance<PointerAction.Swipe>())
        g.up(0, 300)
        g.up(1, 300)
        assertEquals(emptyList(), g.up(2, 300)) // not a middle click
    }
}

class MultiFingerSwipeTest {
    @Test
    fun twoFingersAreNotEnough() {
        val s = MultiFingerSwipe(3, 60f)
        s.down(0, 0f, 0f)
        s.down(1, 10f, 0f)
        assertEquals(null, s.move(0, 200f, 0f))
    }

    @Test
    fun leftSwipe() {
        val s = MultiFingerSwipe(3, 60f)
        s.down(0, 300f, 0f)
        s.down(1, 320f, 0f)
        assertTrue(s.down(2, 340f, 0f))
        assertEquals(null, s.move(0, 200f, 0f))
        assertEquals(null, s.move(1, 250f, 0f)) // average -57: not yet
        assertEquals(-1, s.move(2, 260f, 0f))
        assertEquals(null, s.move(2, 100f, 0f)) // once per gesture
    }
}
