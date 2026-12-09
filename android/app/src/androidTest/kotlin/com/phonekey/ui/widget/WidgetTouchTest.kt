package com.phonekey.ui.widget

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.phonekey.core.keyboard.KeyDef
import com.phonekey.core.keyboard.KeyLayouts
import com.phonekey.hid.PointerSink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Real MotionEvents through the trackpad and key views. */
@RunWith(AndroidJUnit4::class)
class WidgetTouchTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val dp = context.resources.displayMetrics.density

    private class Recorder : PointerSink {
        val events = ArrayList<String>()
        var moved = 0f
        var scrolled = 0f
        override fun move(dx: Float, dy: Float) { moved += dx }
        override fun scroll(dxDp: Float, dyDp: Float) { scrolled += dyDp }
        override fun press(button: Int) { events += "press$button" }
        override fun release(button: Int) { events += "release$button" }
        override fun click(button: Int) { events += "click$button" }
    }

    private fun <V : View> laidOut(view: V, width: Int, height: Int): V {
        instrumentation.runOnMainSync {
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, width, height)
        }
        return view
    }

    /** Sends one MotionEvent; [points] are (pointer id, x, y) of every finger down after the action. */
    private fun View.touch(action: Int, time: Long, actionIndex: Int, vararg points: Triple<Int, Float, Float>) {
        val props = points.map { MotionEvent.PointerProperties().apply { id = it.first; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val coords = points.map { MotionEvent.PointerCoords().apply { x = it.second; y = it.third; pressure = 1f; size = 1f } }
        val event = MotionEvent.obtain(
            0, time, action or (actionIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), points.size,
            props.toTypedArray(), coords.toTypedArray(), 0, 0, 1f, 1f, 0, 0, 0, 0,
        )
        instrumentation.runOnMainSync { dispatchTouchEvent(event) }
        event.recycle()
    }

    private fun trackpad(): Pair<TrackpadView, Recorder> {
        val recorder = Recorder()
        val view = TrackpadView(context).also { it.mouse = recorder }
        return laidOut(view, (300 * dp).toInt(), (300 * dp).toInt()) to recorder
    }

    @Test
    fun tapClicksLeft() {
        val (pad, rec) = trackpad()
        val t = SystemClock.uptimeMillis()
        pad.touch(MotionEvent.ACTION_DOWN, t, 0, Triple(0, 100 * dp, 100 * dp))
        pad.touch(MotionEvent.ACTION_UP, t + 80, 0, Triple(0, 100 * dp, 100 * dp))
        assertEquals(listOf("click1"), rec.events)
    }

    @Test
    fun dragMovesThePointer() {
        val (pad, rec) = trackpad()
        val t = SystemClock.uptimeMillis()
        pad.touch(MotionEvent.ACTION_DOWN, t, 0, Triple(0, 50 * dp, 100 * dp))
        for (i in 1..10) pad.touch(MotionEvent.ACTION_MOVE, t + i * 10, 0, Triple(0, (50 + i * 10) * dp, 100 * dp))
        pad.touch(MotionEvent.ACTION_UP, t + 120, 0, Triple(0, 150 * dp, 100 * dp))
        assertTrue("moved ${rec.moved}", rec.moved > 100)
        assertEquals(emptyList<String>(), rec.events)
    }

    @Test
    fun twoFingerTapClicksRight() {
        val (pad, rec) = trackpad()
        val t = SystemClock.uptimeMillis()
        val a = Triple(0, 100 * dp, 100 * dp)
        val b = Triple(1, 160 * dp, 100 * dp)
        pad.touch(MotionEvent.ACTION_DOWN, t, 0, a)
        pad.touch(MotionEvent.ACTION_POINTER_DOWN, t + 10, 1, a, b)
        pad.touch(MotionEvent.ACTION_POINTER_UP, t + 80, 1, a, b)
        pad.touch(MotionEvent.ACTION_UP, t + 90, 0, a)
        assertEquals(listOf("click2"), rec.events)
    }

    @Test
    fun twoFingerDragScrolls() {
        val (pad, rec) = trackpad()
        val t = SystemClock.uptimeMillis()
        pad.touch(MotionEvent.ACTION_DOWN, t, 0, Triple(0, 100 * dp, 50 * dp))
        pad.touch(MotionEvent.ACTION_POINTER_DOWN, t + 5, 1, Triple(0, 100 * dp, 50 * dp), Triple(1, 160 * dp, 50 * dp))
        pad.touch(MotionEvent.ACTION_MOVE, t + 50, 0, Triple(0, 100 * dp, 110 * dp), Triple(1, 160 * dp, 110 * dp))
        assertEquals(60f, rec.scrolled, 1f)
    }

    @Test
    fun buttonStripHoldsTheButton() {
        val (pad, rec) = trackpad()
        val t = SystemClock.uptimeMillis()
        val bottom = 300 * dp - 10 * dp
        pad.touch(MotionEvent.ACTION_DOWN, t, 0, Triple(0, 50 * dp, bottom))
        pad.touch(MotionEvent.ACTION_UP, t + 500, 0, Triple(0, 50 * dp, bottom))
        assertEquals(listOf("press1", "release1"), rec.events)
    }

    @Test
    fun keysFollowEachFinger() {
        val view = laidOut(KeyboardView(context).also { it.layout = KeyLayouts.FULL }, 1500, 600)
        val events = ArrayList<String>()
        view.listener = object : KeyboardView.Listener {
            override fun onKeyDown(key: KeyDef) { events += "+${key.label}" }
            override fun onKeyUp(key: KeyDef) { events += "-${key.label}" }
        }
        // Row 5 (index 4) starts with a 2.25-unit Shift; A-row (index 3) has Caps then A.
        val shift = Triple(0, 50f, 450f)
        val a = Triple(1, 1.75f * 100 + 50, 350f)
        val t = SystemClock.uptimeMillis()
        view.touch(MotionEvent.ACTION_DOWN, t, 0, shift)
        view.touch(MotionEvent.ACTION_POINTER_DOWN, t + 10, 1, shift, a)
        view.touch(MotionEvent.ACTION_POINTER_UP, t + 50, 1, shift, a)
        view.touch(MotionEvent.ACTION_UP, t + 60, 0, shift)
        assertEquals(listOf("+Shift", "+A", "-A", "-Shift"), events)
    }

    @Test
    fun spaceTypesOnReleaseAndSlidingMovesTheCursor() {
        val view = laidOut(KeyboardView(context).also { it.layout = KeyLayouts.FULL }, 1500, 600)
        val events = ArrayList<String>()
        view.listener = object : KeyboardView.Listener {
            override fun onKeyDown(key: KeyDef) { events += "+${key.label.ifEmpty { "Space" }}" }
            override fun onKeyUp(key: KeyDef) { events += "-${key.label.ifEmpty { "Space" }}" }
        }
        // Space spans units 3.5–9.5 of the bottom row.
        val t = SystemClock.uptimeMillis()
        view.touch(MotionEvent.ACTION_DOWN, t, 0, Triple(0, 600f, 550f))
        assertEquals(emptyList<String>(), events) // nothing until we know it isn't a slide
        view.touch(MotionEvent.ACTION_UP, t + 50, 0, Triple(0, 600f, 550f))
        assertEquals(listOf("+Space", "-Space"), events)

        events.clear()
        view.touch(MotionEvent.ACTION_DOWN, t + 100, 0, Triple(0, 600f, 550f))
        view.touch(MotionEvent.ACTION_MOVE, t + 150, 0, Triple(0, 600f + 40 * dp, 550f))
        view.touch(MotionEvent.ACTION_UP, t + 200, 0, Triple(0, 600f + 40 * dp, 550f))
        assertEquals(List(4) { listOf("+→", "-→") }.flatten(), events)
    }
}
