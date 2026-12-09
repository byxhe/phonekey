package com.phonekey.core

/** The standard 두벌식 layout: which US-layout key types which jamo. */
object Dubeolsik {
    private val JAMO_BY_KEY: Map<Char, Char> = mapOf(
        'q' to 'ㅂ', 'w' to 'ㅈ', 'e' to 'ㄷ', 'r' to 'ㄱ', 't' to 'ㅅ',
        'y' to 'ㅛ', 'u' to 'ㅕ', 'i' to 'ㅑ', 'o' to 'ㅐ', 'p' to 'ㅔ',
        'a' to 'ㅁ', 's' to 'ㄴ', 'd' to 'ㅇ', 'f' to 'ㄹ', 'g' to 'ㅎ',
        'h' to 'ㅗ', 'j' to 'ㅓ', 'k' to 'ㅏ', 'l' to 'ㅣ',
        'z' to 'ㅋ', 'x' to 'ㅌ', 'c' to 'ㅊ', 'v' to 'ㅍ',
        'b' to 'ㅠ', 'n' to 'ㅜ', 'm' to 'ㅡ',
        'Q' to 'ㅃ', 'W' to 'ㅉ', 'E' to 'ㄸ', 'R' to 'ㄲ', 'T' to 'ㅆ',
        'O' to 'ㅒ', 'P' to 'ㅖ',
    )
    private val KEY_BY_JAMO = JAMO_BY_KEY.entries.associate { (key, jamo) -> jamo to key }

    /** The jamo a key types in Korean mode; Shift on a key without a double jamo types the plain one. */
    fun jamoFor(key: Char): Char? = JAMO_BY_KEY[key] ?: JAMO_BY_KEY[key.lowercaseChar()]

    /** Keys for a simple or compound jamo, e.g. ㅘ → "hk", ㄳ → "rt". */
    fun keysForJamo(jamo: Char): String? {
        KEY_BY_JAMO[jamo]?.let { return it.toString() }
        val (first, second) = Hangul.VOWEL_PAIRS[jamo] ?: Hangul.FINAL_PAIRS[jamo] ?: return null
        return "${KEY_BY_JAMO.getValue(first)}${KEY_BY_JAMO.getValue(second)}"
    }

    /** Keys for a syllable, e.g. 값 → "rkqt". */
    fun keysForSyllable(c: Char): String {
        val parts = Hangul.decompose(c)
        return buildString {
            append(keysForJamo(parts.cho)!!)
            append(keysForJamo(parts.jung)!!)
            parts.jong?.let { append(keysForJamo(it)!!) }
        }
    }
}
