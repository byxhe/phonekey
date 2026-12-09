package com.phonekey.core

/**
 * Models what the receiving device shows as it gets our keystrokes: an IME composing 두벌식
 * from a physical keyboard the way Windows and Samsung Keyboard do, including 도깨비불
 * (한 + ㅏ → 하나) and jamo-by-jamo Backspace while composing (한 → 하 → ㅎ).
 */
class ReceiverSimulator(mode: InputMode) {
    var mode: InputMode = mode
        private set

    private val committed = StringBuilder()
    private var cho: Char? = null
    private var jung: Char? = null
    private var jong: Char? = null

    /** Jamo typed into the syllable being composed, in order; Backspace removes the last one. */
    private val keys = ArrayList<Char>()

    val isComposing: Boolean get() = keys.isNotEmpty()

    val text: String get() = committed.toString() + composing()

    fun copy(): ReceiverSimulator = ReceiverSimulator(mode).also {
        it.committed.append(committed)
        it.cho = cho
        it.jung = jung
        it.jong = jong
        it.keys.addAll(keys)
    }

    /** A copy of this receiver after it gets [strokes]. */
    fun after(strokes: List<KeyStroke>): ReceiverSimulator = copy().also { sim -> strokes.forEach(sim::press) }

    fun press(stroke: KeyStroke) {
        when (stroke) {
            is KeyStroke.Key -> {
                val jamo = if (mode == InputMode.KOREAN) Dubeolsik.jamoFor(stroke.ch) else null
                if (jamo != null) {
                    type(jamo)
                } else {
                    commit()
                    committed.append(stroke.ch)
                }
            }
            KeyStroke.HanEng -> {
                commit()
                mode = mode.toggled()
            }
            KeyStroke.Backspace -> backspace()
        }
    }

    private fun backspace() {
        if (keys.isNotEmpty()) {
            val remaining = keys.subList(0, keys.lastIndex).toList()
            clearSyllable()
            remaining.forEach(::type)
        } else if (committed.isNotEmpty()) {
            committed.setLength(committed.length - 1)
        }
    }

    private fun type(jamo: Char) {
        if (Hangul.isVowel(jamo)) typeVowel(jamo) else typeConsonant(jamo)
    }

    private fun typeConsonant(c: Char) {
        val l = cho
        val t = jong
        when {
            keys.isEmpty() -> cho = c
            jung == null -> {
                // Only an initial so far; two consonants can form a cluster on their own (ㄱ + ㅅ → ㄳ).
                val cluster = Hangul.combineFinal(l!!, c)
                if (cluster != null) cho = cluster else startSyllable(c)
            }
            l == null -> startSyllable(c) // a lone vowel takes no final
            t == null -> if (Hangul.canBeFinal(c)) jong = c else startSyllable(c)
            else -> {
                val cluster = Hangul.combineFinal(t, c)
                if (cluster != null) jong = cluster else startSyllable(c)
            }
        }
        keys.add(c)
    }

    private fun typeVowel(v: Char) {
        val l = cho
        val u = jung
        val t = jong
        when {
            keys.isEmpty() -> jung = v
            u == null -> {
                // A lone cluster like ㄳ gives its second consonant to the new syllable.
                val split = Hangul.FINAL_PAIRS[l]
                if (split != null) {
                    cho = split.first
                    commit()
                    cho = split.second
                    keys.add(split.second)
                }
                jung = v
            }
            t == null -> {
                val combined = Hangul.combineVowel(u, v)
                if (combined != null) {
                    jung = combined
                } else {
                    commit()
                    jung = v
                }
            }
            else -> {
                // 도깨비불: the final (or the second half of a compound final) starts the next syllable.
                val split = Hangul.FINAL_PAIRS[t]
                val moved = split?.second ?: t
                jong = split?.first
                commit()
                cho = moved
                keys.add(moved)
                jung = v
            }
        }
        keys.add(v)
    }

    private fun startSyllable(c: Char) {
        commit()
        cho = c
    }

    private fun commit() {
        committed.append(composing())
        clearSyllable()
    }

    private fun clearSyllable() {
        cho = null
        jung = null
        jong = null
        keys.clear()
    }

    private fun composing(): String {
        val l = cho
        val v = jung
        return when {
            l != null && v != null -> Hangul.compose(l, v, jong).toString()
            l != null -> l.toString()
            v != null -> v.toString()
            else -> ""
        }
    }
}
