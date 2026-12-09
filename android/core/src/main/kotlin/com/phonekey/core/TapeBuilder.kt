package com.phonekey.core

/**
 * The keystrokes that make a receiver starting in some mode, with nothing composing, show [text].
 * Characters with no key (emoji, Hanja, …) are dropped and counted in [skipped].
 */
class Tape(val strokes: List<KeyStroke>, val text: String, val endMode: InputMode, val skipped: Int)

object TapeBuilder {
    /** Switching to English and back commits whatever the IME is composing without typing anything. */
    private val COMPOSITION_BREAK = listOf(KeyStroke.HanEng, KeyStroke.HanEng)

    fun build(text: String, startMode: InputMode): Tape {
        val strokes = ArrayList<KeyStroke>()
        var receiver = ReceiverSimulator(startMode)
        val shown = StringBuilder()
        var skipped = 0
        for (c in text) {
            val keys = keysFor(c)
            if (keys == null) {
                skipped++
                continue
            }
            val next = ArrayList<KeyStroke>()
            val mode = modeFor(c)
            if (mode != null && mode != receiver.mode) next += KeyStroke.HanEng
            keys.mapTo(next) { KeyStroke.Key(it) }

            shown.append(c)
            val expected = shown.toString()
            var result = receiver.after(next)
            if (result.text != expected) {
                // The IME would merge c into the previous syllable (committed 안 + ㅈ → 앉).
                next.addAll(0, COMPOSITION_BREAK)
                result = receiver.after(next)
                if (result.text != expected) {
                    shown.setLength(shown.length - 1)
                    skipped++
                    continue
                }
            }
            strokes += next
            receiver = result
        }
        return Tape(strokes, shown.toString(), receiver.mode, skipped)
    }

    private fun keysFor(c: Char): String? = when {
        Hangul.isSyllable(c) -> Dubeolsik.keysForSyllable(c)
        Hangul.isJamo(c) -> Dubeolsik.keysForJamo(c)
        c == '\n' || c == '\t' || c in ' '..'~' -> c.toString()
        else -> null
    }

    /** The mode a character needs; digits, symbols and whitespace type the same in both. */
    private fun modeFor(c: Char): InputMode? = when {
        Hangul.isSyllable(c) || Hangul.isJamo(c) -> InputMode.KOREAN
        c in 'a'..'z' || c in 'A'..'Z' -> InputMode.ENGLISH
        else -> null
    }
}
