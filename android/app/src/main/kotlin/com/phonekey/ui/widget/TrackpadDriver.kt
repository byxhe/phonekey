package com.phonekey.ui.widget

import android.view.View
import com.phonekey.core.trackpad.PointerAcceleration
import com.phonekey.core.trackpad.PointerAction
import com.phonekey.core.trackpad.TrackpadGestures
import com.phonekey.hid.PointerSink
import com.phonekey.ui.KeyFeedback
import kotlin.math.hypot

/**
 * Touch points (in dp) to mouse actions, with pointer acceleration and feedback. Shared by
 * [TrackpadView] and the Compose trackpad laid over the keys; call [tick] regularly while any
 * finger is down so a long press is noticed.
 */
class TrackpadDriver {
    var mouse: PointerSink? = null
    var feedback: KeyFeedback? = null

    /** For haptics. */
    var view: View? = null
    var sensitivity = 1f

    /** Three fingers swept sideways: +1 right, -1 left. */
    var onSwipe: (Int) -> Unit = {}

    private val gestures = TrackpadGestures(touchSlop = TOUCH_SLOP_DP)
    private val lastMoveTime = HashMap<Int, Long>()

    val isTouched: Boolean get() = lastMoveTime.isNotEmpty()

    fun down(id: Int, x: Float, y: Float, time: Long) {
        lastMoveTime[id] = time
        apply(gestures.down(id, x, y, time))
    }

    fun move(id: Int, x: Float, y: Float, time: Long) {
        val last = lastMoveTime[id] ?: return
        val dt = (time - last).coerceAtLeast(1)
        lastMoveTime[id] = time
        for (action in gestures.move(id, x, y)) {
            if (action is PointerAction.Move) {
                val gain = PointerAcceleration.gain(hypot(action.dx, action.dy) / dt, sensitivity) * COUNTS_PER_DP
                mouse?.move(action.dx * gain, action.dy * gain)
            } else {
                apply(listOf(action))
            }
        }
    }

    fun up(id: Int, time: Long) {
        if (lastMoveTime.remove(id) != null) apply(gestures.up(id, time))
    }

    fun tick(time: Long) = apply(gestures.tick(time))

    fun cancel() {
        lastMoveTime.clear()
        apply(gestures.cancel())
    }

    private fun apply(actions: List<PointerAction>) {
        val view = view
        for (action in actions) when (action) {
            is PointerAction.Move -> mouse?.move(action.dx * COUNTS_PER_DP * sensitivity, action.dy * COUNTS_PER_DP * sensitivity)
            is PointerAction.Scroll -> mouse?.scroll(action.dx, action.dy)
            is PointerAction.Click -> {
                mouse?.click(action.button)
                view?.let { feedback?.button(it) }
            }
            is PointerAction.Press -> {
                mouse?.press(action.button)
                view?.let { feedback?.longPress(it) }
            }
            is PointerAction.Release -> mouse?.release(action.button)
            is PointerAction.Swipe -> {
                view?.let { feedback?.longPress(it) }
                onSwipe(action.direction)
            }
        }
    }

    companion object {
        const val TOUCH_SLOP_DP = 8f
        const val TICK_MS = 50L

        /** Mouse counts per dp of finger travel at 1× gain. */
        const val COUNTS_PER_DP = 2f
    }
}
