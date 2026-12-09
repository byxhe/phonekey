package com.phonekey.ui.widget

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import com.phonekey.core.hid.UsKeyboard
import com.phonekey.core.keyboard.CursorSlide
import com.phonekey.core.keyboard.KeyDef
import com.phonekey.core.keyboard.KeyKind
import com.phonekey.core.keyboard.KeyLayout
import com.phonekey.core.keyboard.KeyLayouts
import com.phonekey.core.trackpad.MultiFingerSwipe
import com.phonekey.ui.KeyFeedback
import com.phonekey.ui.skin.Skin
import com.phonekey.ui.skin.Skins

/**
 * On-screen keys. Each finger works its own key, so several can be down at once (Shift+A,
 * Ctrl+Alt+Del). Modifiers, arrows and other function keys go down on touch and stay down while
 * held; characters type when the finger lifts, as on phone keyboards, so a three-finger swipe
 * over the keys can be told apart from typing. Sliding on the space bar moves the text cursor.
 */
class KeyboardView(context: Context) : View(context) {
    interface Listener {
        fun onKeyDown(key: KeyDef)
        fun onKeyUp(key: KeyDef)

        /** Three fingers swept sideways over the keys: +1 right, -1 left. */
        fun onSwipe(direction: Int) {}
    }

    var listener: Listener? = null
    var feedback: KeyFeedback? = null

    var layout: KeyLayout = KeyLayouts.SPECIAL
        set(value) {
            if (field === value) return
            releaseAll()
            field = value
            computeRects()
            invalidate()
        }

    var skin: Skin = Skins.BASIC
        set(value) {
            field = value
            invalidate()
        }

    /** Show jamo as the main label: the receiver is in Korean mode. */
    var koreanLabels = true
        set(value) {
            field = value
            invalidate()
        }

    var activeModifiers = 0
        set(value) {
            field = value
            invalidate()
        }

    var fnOn = false
        set(value) {
            field = value
            invalidate()
        }

    var capsOn = false
        set(value) {
            field = value
            invalidate()
        }

    /** Space between keycaps. */
    var keyGapDp = 2.5f
        set(value) {
            field = value
            invalidate()
        }

    private val dp = resources.displayMetrics.density
    private val keys = ArrayList<KeyDef>()
    private val cells = ArrayList<RectF>()
    private enum class Touch {
        /** A character: typed when the finger lifts. */
        TAP,

        /** Sent down on touch, up on release. */
        HOLD,

        /** The space bar: a space on release, or cursor keys while sliding. */
        SLIDE,

        /** Part of a swipe gesture: does nothing. */
        IGNORED,
    }

    private val pointerKeys = HashMap<Int, Int>() // pointer id → key index
    private val touches = HashMap<Int, Touch>()
    private val slides = HashMap<Int, CursorSlide>()
    private val swipe = MultiFingerSwipe(fingers = 3, distance = SWIPE_DP * resources.displayMetrics.density)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val box = RectF()
    private val cap = RectF()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = computeRects()

    private fun computeRects() {
        keys.clear()
        cells.clear()
        if (width == 0 || height == 0) return
        val unitX = width / layout.maxUnits
        val unitY = height / layout.heightUnits
        for (p in layout.placed) {
            keys += p.key
            cells += RectF(p.x * unitX, p.y * unitY, (p.x + p.width) * unitX, (p.y + p.height) * unitY)
        }
    }

    // Keys go down and up with each finger; there is no click.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                val id = event.getPointerId(i)
                val x = event.getX(i)
                val y = event.getY(i)
                if (swipe.down(id, x, y)) {
                    ignoreAll()
                    touches[id] = Touch.IGNORED
                    return true
                }
                val index = cells.indexOfFirst { it.contains(x, y) }
                if (index < 0 || keys[index].kind == KeyKind.SPACER) return true
                val key = keys[index]
                pointerKeys[id] = index
                feedback?.key(this)
                touches[id] = when {
                    key.code == UsKeyboard.SPACE -> {
                        slides[id] = CursorSlide(SLIDE_START_DP, SLIDE_STEP_X_DP, SLIDE_STEP_Y_DP).also { it.start(x / dp, y / dp) }
                        Touch.SLIDE
                    }
                    key.kind == KeyKind.CHAR -> Touch.TAP
                    else -> {
                        listener?.onKeyDown(key)
                        Touch.HOLD
                    }
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until event.pointerCount) {
                val id = event.getPointerId(i)
                val x = event.getX(i)
                val y = event.getY(i)
                swipe.move(id, x, y)?.let { listener?.onSwipe(it) }
                if (touches[id] != Touch.SLIDE) continue
                for (code in slides.getValue(id).move(x / dp, y / dp)) {
                    val arrow = KeyLayouts.arrow(code)
                    listener?.onKeyDown(arrow)
                    listener?.onKeyUp(arrow)
                    feedback?.tick(this)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = event.getPointerId(event.actionIndex)
                swipe.up(id)
                val index = pointerKeys.remove(id)
                val slide = slides.remove(id)
                when (touches.remove(id)) {
                    Touch.TAP -> tap(keys[index!!])
                    Touch.HOLD -> listener?.onKeyUp(keys[index!!])
                    Touch.SLIDE -> if (slide?.isSliding == false) tap(keys[index!!])
                    Touch.IGNORED, null -> Unit
                }
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        return true
    }

    private fun tap(key: KeyDef) {
        listener?.onKeyDown(key)
        listener?.onKeyUp(key)
    }

    /** A swipe began: nothing its fingers touched types; held keys let go. */
    private fun ignoreAll() {
        for ((id, touch) in touches) {
            if (touch == Touch.HOLD) pointerKeys[id]?.let { listener?.onKeyUp(keys[it]) }
            touches[id] = Touch.IGNORED
        }
        pointerKeys.clear()
        slides.clear()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        releaseAll()
        super.onDetachedFromWindow()
    }

    private fun releaseAll() {
        // Only held keys were sent down.
        val held = pointerKeys.filterKeys { touches[it] == Touch.HOLD }.values.toList()
        pointerKeys.clear()
        touches.clear()
        slides.clear()
        held.forEach { listener?.onKeyUp(keys[it]) }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        // Not drawColor: inside Compose the canvas isn't clipped to this view.
        fill.color = skin.background
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        val gap = keyGapDp * dp
        val radius = skin.radiusDp * dp
        val depth = skin.depthDp * dp
        val pressed = pointerKeys.values.toSet()
        for (i in keys.indices) {
            val key = keys[i]
            if (key.kind == KeyKind.SPACER) continue
            val cell = cells[i]
            val isPressed = i in pressed
            val (face, side) = colors(key)
            box.set(cell.left + gap, cell.top + gap, cell.right - gap, cell.bottom - gap)

            // The keycap sits `lift` above the plate and sinks when pressed.
            val lift = if (isPressed) depth * 0.25f else depth
            fill.color = side
            canvas.drawRoundRect(box, radius, radius, fill)
            cap.set(box.left, box.top + (depth - lift), box.right, box.bottom - lift)
            fill.color = if (isPressed) blend(face, skin.keyPressed, if (depth > 2 * dp) 0.5f else 1f) else face
            canvas.drawRoundRect(cap, radius, radius, fill)
            if (skin.dish) {
                val inset = minOf(cap.width(), cap.height()) * 0.12f
                fill.color = blend(fill.color, Color.WHITE, 0.18f)
                canvas.drawRoundRect(cap.left + inset, cap.top + inset * 0.6f, cap.right - inset, cap.bottom - inset * 1.4f, radius, radius, fill)
            }
            if (skin.rgb) {
                val glow = Color.HSVToColor(floatArrayOf(360f * cell.centerX() / width, 0.85f, 1f))
                if (isPressed) {
                    fill.color = (glow and 0x00FFFFFF) or 0x55000000
                    canvas.drawRoundRect(cap, radius, radius, fill)
                }
                stroke.strokeWidth = 1.2f * dp
                stroke.color = glow
                canvas.drawRoundRect(cap, radius, radius, stroke)
            }
            if (isActive(key)) {
                stroke.strokeWidth = 2.5f * dp
                stroke.color = skin.accent
                canvas.drawRoundRect(cap, radius, radius, stroke)
            }
            drawLabels(canvas, key, cap)
        }
    }

    private fun drawLabels(canvas: Canvas, key: KeyDef, cap: RectF) {
        val shift = activeModifiers and SHIFT_BITS != 0
        val main = if (key.code == UsKeyboard.ENTER || key.code == UsKeyboard.ESCAPE) skin.specialText else skin.keyText
        val big = minOf(cap.height() * 0.46f, cap.width() * 0.6f)
        val small = big * 0.5f
        val jamo = key.jamo
        val shiftLabel = key.shiftLabel
        val hint = key.hint
        when {
            key.kind == KeyKind.CHAR && jamo != null -> {
                val latin = if (shift != capsOn) key.label else key.label.lowercase()
                val korean = (if (shift) key.shiftJamo ?: jamo else jamo).toString()
                if (koreanLabels) {
                    centered(canvas, korean, cap, big, main)
                    corner(canvas, latin, cap, small, skin.keySubText, top = true)
                } else {
                    centered(canvas, latin, cap, big, main)
                    corner(canvas, korean, cap, small, skin.keySubText, top = false)
                }
            }
            key.kind == KeyKind.CHAR && shiftLabel != null -> {
                centered(canvas, if (shift) shiftLabel else key.label, cap, big * 0.9f, main)
                corner(canvas, if (shift) key.label else shiftLabel, cap, small, skin.keySubText, top = true)
            }
            key.code == UsKeyboard.SPACE -> Unit
            hint != null -> {
                centered(canvas, key.label, cap, big * 0.62f, main)
                corner(canvas, hint, cap, small * 0.8f, skin.keySubText, top = false)
            }
            else -> centered(canvas, key.label, cap, big * 0.62f, main)
        }
    }

    private fun centered(canvas: Canvas, label: String, cap: RectF, size: Float, color: Int) {
        text.textSize = size
        val w = text.measureText(label)
        if (w > cap.width() * 0.86f) text.textSize = size * cap.width() * 0.86f / w
        text.color = color
        text.textAlign = Paint.Align.CENTER
        canvas.drawText(label, cap.centerX(), cap.centerY() - (text.ascent() + text.descent()) / 2, text)
    }

    private fun corner(canvas: Canvas, label: String, cap: RectF, size: Float, color: Int, top: Boolean) {
        text.textSize = size
        text.color = color
        val pad = cap.width() * 0.12f
        if (top) {
            text.textAlign = Paint.Align.LEFT
            canvas.drawText(label, cap.left + pad, cap.top + pad - text.ascent(), text)
        } else {
            text.textAlign = Paint.Align.RIGHT
            canvas.drawText(label, cap.right - pad, cap.bottom - pad - text.descent(), text)
        }
        text.textAlign = Paint.Align.CENTER
    }

    private fun colors(key: KeyDef): Pair<Int, Int> = when {
        key.code == UsKeyboard.ENTER || key.code == UsKeyboard.ESCAPE -> skin.specialFace to skin.specialSide
        key.kind == KeyKind.CHAR || key.code == UsKeyboard.SPACE -> skin.keyFace to skin.keySide
        else -> skin.modFace to skin.modSide
    }

    private fun isActive(key: KeyDef): Boolean =
        (key.modifierBit != 0 && activeModifiers and key.modifierBit != 0) ||
            (key.kind == KeyKind.FN_TOGGLE && fnOn) ||
            (key.code == UsKeyboard.CAPS_LOCK && capsOn)

    private companion object {
        const val SHIFT_BITS = 0x22
        const val SLIDE_START_DP = 12f
        const val SLIDE_STEP_X_DP = 10f
        const val SLIDE_STEP_Y_DP = 28f
        const val SWIPE_DP = 70f

        fun blend(from: Int, to: Int, amount: Float): Int {
            fun mix(shift: Int) = ((from shr shift and 0xFF) * (1 - amount) + (to shr shift and 0xFF) * amount).toInt()
            return Color.argb(255, mix(16), mix(8), mix(0))
        }
    }
}
