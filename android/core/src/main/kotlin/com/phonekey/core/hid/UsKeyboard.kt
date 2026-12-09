package com.phonekey.core.hid

import com.phonekey.core.KeyStroke

/** HID keyboard usages (USB HID Usage Tables, page 0x07) for a US layout. */
object UsKeyboard {
    const val MOD_LEFT_CTRL = 0x01
    const val MOD_LEFT_SHIFT = 0x02
    const val MOD_LEFT_ALT = 0x04
    const val MOD_LEFT_GUI = 0x08

    const val ENTER = 0x28
    const val ESCAPE = 0x29
    const val BACKSPACE = 0x2A
    const val TAB = 0x2B
    const val SPACE = 0x2C
    const val CAPS_LOCK = 0x39
    const val F1 = 0x3A // F1–F12 are consecutive
    const val PRINT_SCREEN = 0x46
    const val INSERT = 0x49
    const val HOME = 0x4A
    const val PAGE_UP = 0x4B
    const val DELETE = 0x4C
    const val END = 0x4D
    const val PAGE_DOWN = 0x4E
    const val RIGHT = 0x4F
    const val LEFT = 0x50
    const val DOWN = 0x51
    const val UP = 0x52
    const val NUM_LOCK = 0x53
    const val KEYPAD_SLASH = 0x54 // then *, -, +, Enter, 1–9, 0, . in order
    const val KEYPAD_1 = 0x59
    const val KEYPAD_0 = 0x62
    const val LANG1 = 0x90 // 한/영
    const val LANG2 = 0x91 // 한자

    // Modifier keys as usages; in reports they travel as bits of the first byte.
    const val LEFT_CTRL = 0xE0
    const val LEFT_SHIFT = 0xE1
    const val LEFT_ALT = 0xE2
    const val LEFT_GUI = 0xE3
    const val RIGHT_CTRL = 0xE4
    const val RIGHT_SHIFT = 0xE5
    const val RIGHT_ALT = 0xE6

    data class Usage(val modifiers: Int, val code: Int)

    fun usageFor(stroke: KeyStroke): Usage? = when (stroke) {
        is KeyStroke.Key -> forChar(stroke.ch)
        KeyStroke.HanEng -> Usage(0, LANG1)
        KeyStroke.Backspace -> Usage(0, BACKSPACE)
    }

    fun forChar(c: Char): Usage? = when (c) {
        in 'a'..'z' -> Usage(0, 0x04 + (c - 'a'))
        in 'A'..'Z' -> Usage(MOD_LEFT_SHIFT, 0x04 + (c - 'A'))
        in '1'..'9' -> Usage(0, 0x1E + (c - '1'))
        '0' -> Usage(0, 0x27)
        '\n' -> Usage(0, ENTER)
        '\t' -> Usage(0, TAB)
        ' ' -> Usage(0, SPACE)
        else -> SYMBOLS[c]
    }

    private val SYMBOLS: Map<Char, Usage> = buildMap {
        fun key(plain: Char, shifted: Char, code: Int) {
            put(plain, Usage(0, code))
            put(shifted, Usage(MOD_LEFT_SHIFT, code))
        }
        key('-', '_', 0x2D)
        key('=', '+', 0x2E)
        key('[', '{', 0x2F)
        key(']', '}', 0x30)
        key('\\', '|', 0x31)
        key(';', ':', 0x33)
        key('\'', '"', 0x34)
        key('`', '~', 0x35)
        key(',', '<', 0x36)
        key('.', '>', 0x37)
        key('/', '?', 0x38)
        "!@#$%^&*(".forEachIndexed { i, c -> put(c, Usage(MOD_LEFT_SHIFT, 0x1E + i)) }
        put(')', Usage(MOD_LEFT_SHIFT, 0x27))
    }
}

/** Input report bodies for [ReportDescriptor.KEYBOARD_ID] (without the report ID byte). */
object KeyboardReport {
    fun of(modifiers: Int, code: Int = 0): ByteArray =
        byteArrayOf(modifiers.toByte(), 0, code.toByte(), 0, 0, 0, 0, 0)

    /** Up to six keys held at once; any beyond that are left out. */
    fun of(modifiers: Int, codes: Collection<Int>): ByteArray {
        val report = of(modifiers)
        codes.take(6).forEachIndexed { i, code -> report[2 + i] = code.toByte() }
        return report
    }

    val RELEASE: ByteArray get() = of(0)
}
