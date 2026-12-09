package com.phonekey.core

/** One key press sent to the receiver. */
sealed interface KeyStroke {
    /** A key on a US layout, named by the ASCII character it types in English mode ('\n' is Enter). */
    data class Key(val ch: Char) : KeyStroke

    /** The Korean keyboard's 한/영 key (HID usage LANG1). */
    data object HanEng : KeyStroke

    data object Backspace : KeyStroke
}

enum class InputMode {
    KOREAN, ENGLISH;

    fun toggled(): InputMode = if (this == KOREAN) ENGLISH else KOREAN
}

/** Compact notation used in logs and test vectors: ␣ space, ↵ Enter, ⇥ Tab, ⇄ 한/영, ⌫ Backspace. */
fun KeyStroke.label(): String = when (this) {
    is KeyStroke.Key -> when (ch) {
        ' ' -> "␣"
        '\n' -> "↵"
        '\t' -> "⇥"
        else -> ch.toString()
    }
    KeyStroke.HanEng -> "⇄"
    KeyStroke.Backspace -> "⌫"
}

fun List<KeyStroke>.label(): String = joinToString("") { it.label() }
