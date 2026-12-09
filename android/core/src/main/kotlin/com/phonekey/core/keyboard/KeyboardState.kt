package com.phonekey.core.keyboard

import com.phonekey.core.hid.KeyboardReport

/**
 * Turns on-screen key presses into keyboard reports, with modifiers that work both ways people
 * use touch keyboards: held down with one finger while another taps a key (Ctrl+C), or tapped
 * alone to apply to the next key. Tapping a waiting modifier again sends it by itself
 * (Win, Win opens the Start menu) and clears it.
 */
class KeyboardState {
    /** Keys down, in order, with the modifiers each always sends. */
    private val pressed = LinkedHashMap<Int, Int>()

    /** Modifier bits physically held. */
    private var held = 0

    /** Held modifiers already sent along with a key; releasing them must reach the receiver. */
    private var heldUsed = 0

    /** One-shot modifiers waiting for the next key. */
    var latched = 0
        private set

    /** Modifiers the next key would get: for drawing Shift labels and highlights. */
    val activeModifiers: Int get() = held or latched

    fun down(key: KeyDef): List<ByteArray> {
        val bit = key.modifierBit
        return when {
            bit != 0 -> {
                held = held or bit
                emptyList()
            }
            key.code == 0 -> emptyList()
            else -> {
                pressed[key.code] = key.modifiers
                heldUsed = heldUsed or held
                listOf(report())
            }
        }
    }

    fun up(key: KeyDef): List<ByteArray> {
        val bit = key.modifierBit
        if (bit != 0) {
            held = held and bit.inv()
            return when {
                heldUsed and bit != 0 -> {
                    heldUsed = heldUsed and bit.inv()
                    listOf(report())
                }
                latched and bit != 0 -> {
                    latched = latched and bit.inv()
                    listOf(KeyboardReport.of(bit or currentModifiers()), report())
                }
                else -> {
                    latched = latched or bit
                    emptyList()
                }
            }
        }
        if (key.code == 0 || pressed.remove(key.code) == null) return emptyList()
        if (pressed.isEmpty()) latched = 0
        return listOf(report())
    }

    /** Presses and releases [code] with the active modifiers plus [extraModifiers], using up any one-shot ones. */
    fun tap(code: Int, extraModifiers: Int = 0): List<ByteArray> {
        heldUsed = heldUsed or held
        val press = KeyboardReport.of(held or latched or extraModifiers or keyModifiers(), pressed.keys + code)
        latched = 0
        return listOf(press, report())
    }

    /** Lets go of everything, e.g. when the keys disappear from the screen. */
    fun releaseAll(): List<ByteArray> {
        pressed.clear()
        held = 0
        heldUsed = 0
        latched = 0
        return listOf(KeyboardReport.RELEASE)
    }

    private fun currentModifiers() = (held and heldUsed) or (if (pressed.isNotEmpty()) latched else 0)

    private fun keyModifiers() = pressed.values.fold(0) { all, m -> all or m }

    private fun report() = KeyboardReport.of(currentModifiers() or keyModifiers(), pressed.keys)
}
