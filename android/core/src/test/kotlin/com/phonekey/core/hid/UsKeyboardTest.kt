package com.phonekey.core.hid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class UsKeyboardTest {
    @Test
    fun everyPrintableAsciiHasAKey() {
        for (c in ' '..'~') assertNotNull(UsKeyboard.forChar(c), "no key for '$c'")
    }

    @Test
    fun knownUsages() {
        assertEquals(UsKeyboard.Usage(0, 0x04), UsKeyboard.forChar('a'))
        assertEquals(UsKeyboard.Usage(UsKeyboard.MOD_LEFT_SHIFT, 0x15), UsKeyboard.forChar('R'))
        assertEquals(UsKeyboard.Usage(0, 0x27), UsKeyboard.forChar('0'))
        assertEquals(UsKeyboard.Usage(UsKeyboard.MOD_LEFT_SHIFT, 0x1E), UsKeyboard.forChar('!'))
        assertEquals(UsKeyboard.Usage(UsKeyboard.MOD_LEFT_SHIFT, 0x27), UsKeyboard.forChar(')'))
        assertEquals(UsKeyboard.Usage(UsKeyboard.MOD_LEFT_SHIFT, 0x38), UsKeyboard.forChar('?'))
    }

    @Test
    fun keyboardReportLayout() {
        val report = KeyboardReport.of(UsKeyboard.MOD_LEFT_SHIFT, UsKeyboard.LANG1)
        assertEquals(8, report.size)
        assertEquals(0x02, report[0].toInt())
        assertEquals(0x90, report[2].toInt() and 0xFF)
    }
}

class MouseReportTest {
    @Test
    fun layout() {
        val r = MouseReport.of(MouseReport.LEFT, dx = -2, dy = 300, wheel = 200, pan = -1)
        // Boot mouse order: buttons, X, Y, wheel; then pan.
        assertEquals(listOf(1, 0xFE, 0x7F, 0x7F, 0xFF), r.map { it.toInt() and 0xFF })
    }
}
