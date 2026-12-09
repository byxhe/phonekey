package com.phonekey.core.keyboard

import com.phonekey.core.hid.UsKeyboard
import kotlin.test.Test
import kotlin.test.assertEquals

class KeyboardStateTest {
    private val ctrl = KeyDef("Ctrl", UsKeyboard.LEFT_CTRL, kind = KeyKind.MODIFIER)
    private val win = KeyDef("Win", UsKeyboard.LEFT_GUI, kind = KeyKind.MODIFIER)
    private val c = KeyDef("C", UsKeyboard.forChar('c')!!.code, kind = KeyKind.CHAR)
    private val v = KeyDef("V", UsKeyboard.forChar('v')!!.code, kind = KeyKind.CHAR)

    /** Reports as "modifiers:keys", e.g. "1:6" for Ctrl+C. */
    private fun List<ByteArray>.text() = map { r ->
        val keys = (2 until 8).map { r[it].toInt() and 0xFF }.filter { it != 0 }
        "${r[0].toInt() and 0xFF}:${keys.joinToString(",")}"
    }

    @Test
    fun plainKey() {
        val s = KeyboardState()
        assertEquals(listOf("0:6"), s.down(c).text())
        assertEquals(listOf("0:"), s.up(c).text())
    }

    @Test
    fun heldModifierWithAnotherFinger() {
        val s = KeyboardState()
        assertEquals(emptyList(), s.down(ctrl).text())
        assertEquals(listOf("1:6"), s.down(c).text())
        assertEquals(listOf("1:"), s.up(c).text())
        assertEquals(listOf("1:25"), s.down(v).text())
        assertEquals(listOf("1:"), s.up(v).text())
        assertEquals(listOf("0:"), s.up(ctrl).text())
    }

    @Test
    fun tappedModifierAppliesToTheNextKeyOnly() {
        val s = KeyboardState()
        s.down(ctrl)
        assertEquals(emptyList(), s.up(ctrl).text())
        assertEquals(UsKeyboard.MOD_LEFT_CTRL, s.latched)
        assertEquals(listOf("1:6"), s.down(c).text())
        assertEquals(listOf("0:"), s.up(c).text())
        assertEquals(0, s.latched)
        assertEquals(listOf("0:25"), s.down(v).text())
    }

    @Test
    fun tappingAWaitingModifierAgainSendsItAlone() {
        val s = KeyboardState()
        s.down(win)
        s.up(win)
        s.down(win)
        assertEquals(listOf("8:", "0:"), s.up(win).text())
        assertEquals(0, s.latched)
    }

    @Test
    fun tapUsesLatchedModifiers() {
        val s = KeyboardState()
        s.down(ctrl)
        s.up(ctrl)
        assertEquals(listOf("3:6", "0:"), s.tap(c.code, UsKeyboard.MOD_LEFT_SHIFT).text())
        assertEquals(0, s.latched)
    }

    @Test
    fun twoKeysAtOnce() {
        val s = KeyboardState()
        s.down(c)
        assertEquals(listOf("0:6,25"), s.down(v).text())
        assertEquals(listOf("0:25"), s.up(c).text())
    }

    @Test
    fun symbolKeySendsItsOwnShift() {
        val at = KeyLayouts.PHONE_SYMBOLS.rows.flatten().first { it.label == "@" }
        val s = KeyboardState()
        assertEquals(listOf("2:31"), s.down(at).text())
        assertEquals(listOf("0:"), s.up(at).text())
    }
}
