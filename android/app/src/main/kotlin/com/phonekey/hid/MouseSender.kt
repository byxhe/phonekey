package com.phonekey.hid

import com.phonekey.core.hid.MouseReport
import com.phonekey.core.hid.ReportDescriptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Where trackpad gestures go; [MouseSender] in the app, a recorder in tests. */
interface PointerSink {
    fun move(dx: Float, dy: Float)
    fun scroll(dxDp: Float, dyDp: Float)
    fun press(button: Int)
    fun release(button: Int)
    fun click(button: Int)
}

/**
 * Sends mouse reports. Movement and scrolling accumulate between reports (fractions carry over),
 * so a burst of touch events becomes one report per interval; button changes are never merged.
 */
class MouseSender(private val hid: HidDeviceController) : PointerSink {
    /** Content follows the fingers, as on a phone or a Mac. */
    @Volatile var naturalScroll = true

    private val lock = Any()
    /** Ready-made reports with their report IDs, sent before accumulated movement. */
    private val scripted = ArrayDeque<Pair<Int, ByteArray>>()
    private val buttonStates = ArrayDeque<Int>()
    private var buttons = 0
    private var queuedButtons = 0
    private var dx = 0f
    private var dy = 0f
    private var wheel = 0f
    private var pan = 0f
    private val wake = Channel<Unit>(Channel.CONFLATED)

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            for (unit in wake) {
                while (true) {
                    val (id, report) = nextReport() ?: break
                    hid.sendReport(id, report)
                    delay(REPORT_INTERVAL_MS)
                }
            }
        }
    }

    /** Pointer movement in mouse counts. */
    override fun move(dx: Float, dy: Float) {
        synchronized(lock) {
            this.dx += dx
            this.dy += dy
        }
        wake.trySend(Unit)
    }

    /** Two-finger movement in dp. */
    override fun scroll(dxDp: Float, dyDp: Float) {
        val sign = if (naturalScroll) 1 else -1
        synchronized(lock) {
            // HID wheel +1 scrolls up; AC Pan +1 scrolls right.
            wheel += sign * dyDp / SCROLL_STEP_DP
            pan -= sign * dxDp / SCROLL_STEP_DP
        }
        wake.trySend(Unit)
    }

    override fun press(button: Int) = queueButtons { it or button }

    override fun release(button: Int) = queueButtons { it and button.inv() }

    override fun click(button: Int) {
        press(button)
        release(button)
    }

    /** Sends ready-made mouse reports in order, e.g. a whole swipe, ahead of any accumulated movement. */
    fun script(reports: List<ByteArray>) = enqueue(ReportDescriptor.MOUSE_ID, reports)

    private fun enqueue(id: Int, reports: List<ByteArray>) {
        synchronized(lock) { reports.forEach { scripted.addLast(id to it) } }
        wake.trySend(Unit)
    }

    private fun queueButtons(change: (Int) -> Int) {
        synchronized(lock) {
            queuedButtons = change(queuedButtons)
            buttonStates.addLast(queuedButtons)
        }
        wake.trySend(Unit)
    }

    private fun nextReport(): Pair<Int, ByteArray>? = synchronized(lock) {
        scripted.removeFirstOrNull()?.let { return it }
        val buttonChange = buttonStates.removeFirstOrNull()
        if (buttonChange != null) buttons = buttonChange
        // What doesn't fit in one report (±127) goes out in the next.
        val x = dx.toInt().coerceIn(-MouseReport.MAX_DELTA, MouseReport.MAX_DELTA)
        val y = dy.toInt().coerceIn(-MouseReport.MAX_DELTA, MouseReport.MAX_DELTA)
        val w = wheel.toInt().coerceIn(-MouseReport.MAX_DELTA, MouseReport.MAX_DELTA)
        val p = pan.toInt().coerceIn(-MouseReport.MAX_DELTA, MouseReport.MAX_DELTA)
        if (buttonChange == null && x == 0 && y == 0 && w == 0 && p == 0) return null
        dx -= x
        dy -= y
        wheel -= w
        pan -= p
        ReportDescriptor.MOUSE_ID to MouseReport.of(buttons, x, y, w, p)
    }

    private companion object {
        const val REPORT_INTERVAL_MS = 8L
        const val SCROLL_STEP_DP = 14f
    }
}
