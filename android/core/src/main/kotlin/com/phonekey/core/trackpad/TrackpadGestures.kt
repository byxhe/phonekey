package com.phonekey.core.trackpad

import com.phonekey.core.hid.MouseReport
import kotlin.math.abs
import kotlin.math.hypot

sealed interface PointerAction {
    data class Move(val dx: Float, val dy: Float) : PointerAction

    /** Finger movement while scrolling, not yet in wheel steps. */
    data class Scroll(val dx: Float, val dy: Float) : PointerAction
    data class Click(val button: Int) : PointerAction
    data class Press(val button: Int) : PointerAction
    data class Release(val button: Int) : PointerAction

    /** Three fingers swept sideways: +1 to the right, -1 to the left. */
    data class Swipe(val direction: Int) : PointerAction
}

/**
 * Notices several fingers swept sideways together, for gestures that work over keys or a trackpad.
 * Feed it every touch; [down] returns true once the gesture has enough fingers to be one.
 */
class MultiFingerSwipe(private val fingers: Int = 3, private val distance: Float) {
    private val start = HashMap<Int, Pair<Float, Float>>()
    private val now = HashMap<Int, Pair<Float, Float>>()

    /** The gesture had enough fingers at some point; its touches aren't typing or pointing. */
    var engaged = false
        private set

    /** The swipe happened in this gesture. */
    var fired = false
        private set

    fun down(id: Int, x: Float, y: Float): Boolean {
        if (start.isEmpty()) {
            engaged = false
            fired = false
        }
        start[id] = x to y
        now[id] = x to y
        if (start.size >= fingers) engaged = true
        return engaged
    }

    /** Returns the swipe direction the first time the fingers have moved far enough sideways. */
    fun move(id: Int, x: Float, y: Float): Int? {
        if (id !in start) return null
        now[id] = x to y
        if (!engaged || fired || start.size < fingers) return null
        val dx = start.keys.sumOf { (now.getValue(it).first - start.getValue(it).first).toDouble() }.toFloat() / start.size
        val dy = start.keys.sumOf { (now.getValue(it).second - start.getValue(it).second).toDouble() }.toFloat() / start.size
        if (abs(dx) < distance || abs(dx) < abs(dy) * 1.5f) return null
        fired = true
        return if (dx > 0) 1 else -1
    }

    fun up(id: Int) {
        start.remove(id)
        now.remove(id)
    }
}

/**
 * Laptop-style touchpad gestures from raw touch points (any unit, as long as it's consistent):
 * one finger moves the pointer, tap = left click, two-finger tap = right click, three-finger tap =
 * middle click, two-finger drag = scroll, and long press then move = drag with the left button.
 * Call [tick] regularly while fingers are down so a long press is noticed without movement.
 */
class TrackpadGestures(
    private val touchSlop: Float,
    private val tapTimeoutMs: Long = 250,
    private val longPressMs: Long = 450,
    swipeDistance: Float = touchSlop * 8,
) {
    private val swipe = MultiFingerSwipe(3, swipeDistance)

    private class Point(var x: Float, var y: Float)

    private val points = LinkedHashMap<Int, Point>()
    private var startTime = 0L
    private var maxPoints = 0
    private var travelled = 0f
    private var longPressPossible = false
    private var dragging = false

    fun down(id: Int, x: Float, y: Float, time: Long): List<PointerAction> {
        if (points.isEmpty()) {
            startTime = time
            maxPoints = 0
            travelled = 0f
            longPressPossible = true
        } else {
            longPressPossible = false
        }
        points[id] = Point(x, y)
        maxPoints = maxOf(maxPoints, points.size)
        swipe.down(id, x, y)
        return emptyList()
    }

    fun move(id: Int, x: Float, y: Float): List<PointerAction> {
        val p = points[id] ?: return emptyList()
        val dx = x - p.x
        val dy = y - p.y
        if (dx == 0f && dy == 0f) return emptyList()
        p.x = x
        p.y = y
        travelled += hypot(dx, dy)
        if (travelled > touchSlop) longPressPossible = false
        swipe.move(id, x, y)?.let { return listOf(PointerAction.Swipe(it)) }
        return when (points.size) {
            1 -> listOf(PointerAction.Move(dx, dy))
            // Each finger's movement counts for half of the pair's.
            2 -> listOf(PointerAction.Scroll(dx / 2, dy / 2))
            else -> emptyList()
        }
    }

    fun up(id: Int, time: Long): List<PointerAction> {
        points.remove(id) ?: return emptyList()
        swipe.up(id)
        if (points.isNotEmpty()) return emptyList()
        if (dragging) {
            dragging = false
            return listOf(PointerAction.Release(MouseReport.LEFT))
        }
        val isTap = time - startTime <= tapTimeoutMs && travelled <= touchSlop * maxPoints && !swipe.fired
        if (!isTap) return emptyList()
        val button = when (maxPoints) {
            1 -> MouseReport.LEFT
            2 -> MouseReport.RIGHT
            else -> MouseReport.MIDDLE
        }
        return listOf(PointerAction.Click(button))
    }

    fun tick(time: Long): List<PointerAction> {
        if (!longPressPossible || dragging || points.size != 1 || time - startTime < longPressMs) return emptyList()
        longPressPossible = false
        dragging = true
        return listOf(PointerAction.Press(MouseReport.LEFT))
    }

    fun cancel(): List<PointerAction> {
        points.clear()
        longPressPossible = false
        if (!dragging) return emptyList()
        dragging = false
        return listOf(PointerAction.Release(MouseReport.LEFT))
    }
}

/** Faster finger movement moves the pointer further, like a real touchpad. */
object PointerAcceleration {
    /** [speed] in dp per millisecond; returns the gain for a delta at that speed. */
    fun gain(speed: Float, sensitivity: Float): Float = sensitivity * (0.6f + minOf(speed, 4f) * 0.6f)
}
