package com.phonekey.core.keyboard

import com.phonekey.core.hid.UsKeyboard
import kotlin.math.abs

/**
 * Sliding a finger held on the space bar moves the text cursor, as on Gboard: once it has moved
 * past [startSlop], every [stepX] across is one Left/Right arrow and every [stepY] up or down
 * one Up/Down arrow. A touch that never starts sliding is an ordinary space.
 */
class CursorSlide(private val startSlop: Float, private val stepX: Float, private val stepY: Float) {
    private var originX = 0f
    private var originY = 0f
    private var anchorX = 0f
    private var anchorY = 0f

    var isSliding = false
        private set

    fun start(x: Float, y: Float) {
        originX = x
        originY = y
        isSliding = false
    }

    /** Arrow key usages to send for the finger now at ([x], [y]). */
    fun move(x: Float, y: Float): List<Int> {
        if (!isSliding) {
            if (abs(x - originX) < startSlop && abs(y - originY) < startSlop) return emptyList()
            isSliding = true
            anchorX = originX
            anchorY = originY
        }
        val keys = ArrayList<Int>()
        while (x - anchorX >= stepX) {
            keys += UsKeyboard.RIGHT
            anchorX += stepX
        }
        while (anchorX - x >= stepX) {
            keys += UsKeyboard.LEFT
            anchorX -= stepX
        }
        while (y - anchorY >= stepY) {
            keys += UsKeyboard.DOWN
            anchorY += stepY
        }
        while (anchorY - y >= stepY) {
            keys += UsKeyboard.UP
            anchorY -= stepY
        }
        return keys
    }
}
