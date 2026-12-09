package com.phonekey.ui.widget

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.phonekey.core.hid.MouseReport
import com.phonekey.core.trackpad.TrackpadGestures
import com.phonekey.hid.PointerSink
import com.phonekey.ui.KeyFeedback
import com.phonekey.ui.skin.Skin
import com.phonekey.ui.skin.Skins

/**
 * A laptop touchpad: see [TrackpadGestures] for the gestures. With [showButtons], the bottom strip
 * has left and right buttons that stay down while touched, so one finger can hold a button while
 * another drags.
 */
class TrackpadView(context: Context) : View(context) {
    var mouse: PointerSink? = null
    var feedback: KeyFeedback? = null

    /** Three fingers swept sideways: +1 right, -1 left. */
    var onSwipe: (Int) -> Unit = {}

    var sensitivity = 1f
    var showButtons = true
        set(value) {
            field = value
            invalidate()
        }
    var skin: Skin = Skins.BASIC
        set(value) {
            field = value
            shaderFor = null
            invalidate()
        }

    private val dp = resources.displayMetrics.density
    private val driver = TrackpadDriver().also { it.view = this }
    private val buttonPointers = HashMap<Int, Int>()

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            driver.tick(SystemClock.uptimeMillis())
            if (driver.isTouched) handler.postDelayed(this, TrackpadDriver.TICK_MS)
        }
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val buttonFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val pad = RectF()
    private val button = RectF()
    private var shaderFor: Skin? = null

    private val buttonHeight get() = if (showButtons) BUTTON_HEIGHT_DP * dp else 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        shaderFor = null
    }

    // Touches are gestures, not clicks.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        driver.mouse = mouse
        driver.feedback = feedback
        driver.sensitivity = sensitivity
        driver.onSwipe = onSwipe
        val time = event.eventTime
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                val id = event.getPointerId(i)
                val x = event.getX(i)
                val y = event.getY(i)
                if (showButtons && y >= height - buttonHeight) {
                    val b = if (x < width / 2f) MouseReport.LEFT else MouseReport.RIGHT
                    buttonPointers[id] = b
                    mouse?.press(b)
                    feedback?.button(this)
                    invalidate()
                } else {
                    val first = !driver.isTouched
                    driver.down(id, x / dp, y / dp, time)
                    if (first) handler.postDelayed(ticker, TrackpadDriver.TICK_MS)
                }
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until event.pointerCount) {
                val id = event.getPointerId(i)
                if (id !in buttonPointers) driver.move(id, event.getX(i) / dp, event.getY(i) / dp, time)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = event.getPointerId(event.actionIndex)
                val b = buttonPointers.remove(id)
                if (b != null) {
                    mouse?.release(b)
                    invalidate()
                } else {
                    driver.up(id, time)
                    if (!driver.isTouched) handler.removeCallbacks(ticker)
                }
            }
            MotionEvent.ACTION_CANCEL -> cancel()
        }
        return true
    }

    override fun onDetachedFromWindow() {
        cancel()
        super.onDetachedFromWindow()
    }

    private fun cancel() {
        buttonPointers.values.forEach { mouse?.release(it) }
        buttonPointers.clear()
        handler.removeCallbacks(ticker)
        driver.cancel()
        invalidate()
    }

    // Shaders are rebuilt only when the skin or size changes.
    @SuppressLint("DrawAllocation")
    override fun onDraw(canvas: Canvas) {
        val gap = 6 * dp
        val radius = 16 * dp
        pad.set(edge.strokeWidth, edge.strokeWidth, width - edge.strokeWidth, height - buttonHeight - (if (showButtons) gap else 0f))
        if (shaderFor !== skin) {
            fill.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), skin.padFace, skin.padFaceBottom, Shader.TileMode.CLAMP)
            edge.shader = if (skin.rgb) {
                SweepGradient(width / 2f, height / 2f, intArrayOf(Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED), null)
            } else {
                null
            }
            shaderFor = skin
        }
        canvas.drawRoundRect(pad, radius, radius, fill)
        edge.strokeWidth = (if (skin.rgb) 2f else 1.2f) * dp
        edge.color = skin.padEdge
        canvas.drawRoundRect(pad, radius, radius, edge)

        text.color = skin.padText
        if (pad.height() > 90 * dp) {
            fitted(canvas, "트랙패드", pad.centerY() - 12 * dp, 15 * dp)
            fitted(canvas, "탭 클릭 · 두 손가락 탭 우클릭", pad.centerY() + 10 * dp, 11 * dp)
            fitted(canvas, "두 손가락 스크롤 · 길게 눌러 드래그", pad.centerY() + 26 * dp, 11 * dp)
        }

        if (!showButtons) return
        val pressed = buttonPointers.values.toSet()
        val top = height - buttonHeight
        for ((i, b) in listOf(MouseReport.LEFT, MouseReport.RIGHT).withIndex()) {
            val left = if (i == 0) 0f else width / 2f + gap / 2
            val right = if (i == 0) width / 2f - gap / 2 else width.toFloat()
            button.set(left, top, right, height.toFloat())
            buttonFill.color = if (b in pressed) skin.keyPressed else skin.modFace
            canvas.drawRoundRect(button, 12 * dp, 12 * dp, buttonFill)
            if (skin.rgb) canvas.drawRoundRect(button, 12 * dp, 12 * dp, edge)
            text.color = skin.keyText
            text.textSize = 13 * dp
            canvas.drawText(if (i == 0) "좌클릭" else "우클릭", button.centerX(), button.centerY() - (text.ascent() + text.descent()) / 2, text)
        }
    }

    /** Draws a centered line, shrunk to fit the pad's width. */
    private fun fitted(canvas: Canvas, line: String, y: Float, size: Float) {
        text.textSize = size
        val w = text.measureText(line)
        if (w > pad.width() * 0.9f) text.textSize = size * pad.width() * 0.9f / w
        canvas.drawText(line, pad.centerX(), y, text)
    }

    private companion object {
        const val BUTTON_HEIGHT_DP = 52f
    }
}
