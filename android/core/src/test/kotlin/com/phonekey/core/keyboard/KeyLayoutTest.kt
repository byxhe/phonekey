package com.phonekey.core.keyboard

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KeyLayoutTest {
    private fun widths(layout: KeyLayout) = layout.rows.map { row -> row.sumOf { it.width.toDouble() } }

    @Test
    fun fullLayoutRowsAreEven() {
        assertEquals(List(6) { 15.0 }, widths(KeyLayouts.FULL))
    }

    @Test
    fun portraitKeyboardIsGboardShaped() {
        for (l in listOf(KeyLayouts.GBOARD_LETTERS, KeyLayouts.GBOARD_SYMBOLS, KeyLayouts.GBOARD_SYMBOLS_2)) {
            assertEquals(List(4) { 10.0 }, widths(l))
        }
        val typed = (KeyLayouts.GBOARD_SYMBOLS.rows + KeyLayouts.GBOARD_SYMBOLS_2.rows + KeyLayouts.GBOARD_LETTERS.rows)
            .flatten().filter { it.kind == KeyKind.CHAR }.map { it.label }.toSet()
        for (c in "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~0123456789") assertTrue(c.toString() in typed, "missing $c")
        val letters = KeyLayouts.GBOARD_LETTERS.rows.flatten()
        assertTrue(letters.none { it.code == com.phonekey.core.hid.UsKeyboard.ESCAPE || it.code == com.phonekey.core.hid.UsKeyboard.LEFT_CTRL })
    }

    @Test
    fun fnStaysPut() {
        val on = KeyLayouts.SPECIAL_FN.rows[0].indexOfFirst { it.kind == KeyKind.FN_TOGGLE }
        val off = KeyLayouts.SPECIAL.rows[0].indexOfFirst { it.kind == KeyKind.FN_TOGGLE }
        assertEquals(off, on)
    }

    @Test
    fun macSwapsOptionAndCommand() {
        val row = KeyLayouts.FULL.forMac().rows.last()
        assertEquals(listOf("⌃", "⌥", "⌘"), row.take(3).map { it.label })
        assertEquals(com.phonekey.core.hid.UsKeyboard.LEFT_ALT, row[1].code)
        assertEquals(com.phonekey.core.hid.UsKeyboard.LEFT_GUI, row[2].code)
    }

    @Test
    fun specialBarRowsAreEven() {
        assertEquals(listOf(10.0, 10.0), widths(KeyLayouts.SPECIAL))
        assertEquals(List(6) { 7.25 }.max(), widths(KeyLayouts.SPLIT_LEFT).max())
        assertEquals(listOf(10.0, 10.0), widths(KeyLayouts.SPECIAL_FN))
    }

    @Test
    fun splitHalvesTogetherHaveEveryLetter() {
        val letters = (KeyLayouts.SPLIT_LEFT.rows + KeyLayouts.SPLIT_RIGHT.rows).flatten()
            .filter { it.jamo != null }.map { it.label }.toSet()
        assertEquals(('A'..'Z').map { it.toString() }.toSet(), letters)
    }

    @Test
    fun lettersShowTheirJamo() {
        val keys = KeyLayouts.FULL.rows.flatten().associateBy { it.label }
        assertEquals('ㅎ', keys.getValue("G").jamo)
        assertEquals('ㄲ', keys.getValue("R").shiftJamo)
        assertEquals(null, keys.getValue("A").shiftJamo)
    }

    @Test
    fun phoneLayoutsAreEleventUnitsWide() {
        assertEquals(List(5) { 11.0 }, widths(KeyLayouts.PHONE_LETTERS))
        assertEquals(List(5) { 11.0 }, widths(KeyLayouts.PHONE_SYMBOLS))
    }

    @Test
    fun symbolsPageHasEveryAsciiSymbol() {
        val typed = KeyLayouts.PHONE_SYMBOLS.rows.flatten().filter { it.kind == KeyKind.CHAR }.map { it.label }.toSet()
        for (c in "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~") assertTrue(c.toString() in typed, "missing $c")
    }

    @Test
    fun splittingKeepsEveryKeyAndCutsSpace() {
        val (left, right) = KeyLayouts.PHONE_LETTERS.split()
        for (i in KeyLayouts.PHONE_LETTERS.rows.indices) {
            val whole = KeyLayouts.PHONE_LETTERS.rows[i]
            assertEquals(whole.sumOf { it.width.toDouble() }, (left.rows[i] + right.rows[i]).sumOf { it.width.toDouble() }, 0.001)
        }
        val leftLabels = left.rows.flatten().map { it.label }
        val rightLabels = right.rows.flatten().map { it.label }
        assertTrue("T" in leftLabels && "Y" in rightLabels && "G" in leftLabels && "H" in rightLabels)
        assertTrue(left.rows.last().any { it.code == com.phonekey.core.hid.UsKeyboard.SPACE })
        assertTrue(right.rows.last().any { it.code == com.phonekey.core.hid.UsKeyboard.SPACE })
    }

    @Test
    fun functionLayoutKeysDontOverlap() {
        val keys = KeyLayouts.FUNCTION.placed
        assertEquals(5f, KeyLayouts.FUNCTION.heightUnits)
        for ((i, a) in keys.withIndex()) for (b in keys.drop(i + 1)) {
            val overlap = a.x < b.x + b.width - 0.001f && b.x < a.x + a.width - 0.001f &&
                a.y < b.y + b.height - 0.001f && b.y < a.y + a.height - 0.001f
            assertTrue(!overlap, "${a.key.label} overlaps ${b.key.label}")
        }
        val labels = keys.map { it.key.label }
        for (l in listOf("Esc", "F12", "Ins", "PgDn", "Num", "Enter", "0", ".")) assertTrue(l in labels, "missing $l")
    }

    @Test
    fun rowsBecomePlacedKeys() {
        val placed = KeyLayouts.SPLIT_RIGHT.placed
        // Short rows are pushed to the right edge.
        assertEquals(KeyLayouts.SPLIT_RIGHT.maxUnits, placed.filter { it.y == 4f }.maxOf { it.x + it.width }, 0.001f)
    }
}
