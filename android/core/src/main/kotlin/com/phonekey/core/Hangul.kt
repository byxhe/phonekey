package com.phonekey.core

/** Unicode Hangul syllable arithmetic over compatibility jamo (U+3131–U+3163). */
object Hangul {
    private const val BASE = 0xAC00
    private const val LAST = 0xD7A3
    private const val CHO = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ"
    private const val JUNG = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ"

    /** Finals in Unicode order without the leading "no final", so a final's index is its position + 1. */
    private const val JONG = "ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ"

    /** Compound vowels and the two simple vowels typed to build them. */
    val VOWEL_PAIRS: Map<Char, Pair<Char, Char>> = mapOf(
        'ㅘ' to ('ㅗ' to 'ㅏ'), 'ㅙ' to ('ㅗ' to 'ㅐ'), 'ㅚ' to ('ㅗ' to 'ㅣ'),
        'ㅝ' to ('ㅜ' to 'ㅓ'), 'ㅞ' to ('ㅜ' to 'ㅔ'), 'ㅟ' to ('ㅜ' to 'ㅣ'),
        'ㅢ' to ('ㅡ' to 'ㅣ'),
    )

    /** Compound finals and the two simple consonants typed to build them. */
    val FINAL_PAIRS: Map<Char, Pair<Char, Char>> = mapOf(
        'ㄳ' to ('ㄱ' to 'ㅅ'), 'ㄵ' to ('ㄴ' to 'ㅈ'), 'ㄶ' to ('ㄴ' to 'ㅎ'),
        'ㄺ' to ('ㄹ' to 'ㄱ'), 'ㄻ' to ('ㄹ' to 'ㅁ'), 'ㄼ' to ('ㄹ' to 'ㅂ'),
        'ㄽ' to ('ㄹ' to 'ㅅ'), 'ㄾ' to ('ㄹ' to 'ㅌ'), 'ㄿ' to ('ㄹ' to 'ㅍ'),
        'ㅀ' to ('ㄹ' to 'ㅎ'), 'ㅄ' to ('ㅂ' to 'ㅅ'),
    )

    private val VOWEL_COMBOS = VOWEL_PAIRS.entries.associate { (compound, parts) -> parts to compound }
    private val FINAL_COMBOS = FINAL_PAIRS.entries.associate { (compound, parts) -> parts to compound }

    data class Parts(val cho: Char, val jung: Char, val jong: Char?)

    fun isSyllable(c: Char): Boolean = c.code in BASE..LAST

    fun isJamo(c: Char): Boolean = c in 'ㄱ'..'ㅣ'

    fun isVowel(c: Char): Boolean = c in 'ㅏ'..'ㅣ'

    fun canBeFinal(c: Char): Boolean = c in JONG

    fun combineVowel(first: Char, second: Char): Char? = VOWEL_COMBOS[first to second]

    fun combineFinal(first: Char, second: Char): Char? = FINAL_COMBOS[first to second]

    fun decompose(c: Char): Parts {
        require(isSyllable(c)) { "not a Hangul syllable: $c" }
        val i = c.code - BASE
        val t = i % 28
        return Parts(CHO[i / 588], JUNG[(i % 588) / 28], if (t == 0) null else JONG[t - 1])
    }

    fun compose(cho: Char, jung: Char, jong: Char?): Char {
        val l = CHO.indexOf(cho)
        val v = JUNG.indexOf(jung)
        val t = if (jong == null) 0 else JONG.indexOf(jong) + 1
        require(l >= 0 && v >= 0 && t >= 0) { "invalid jamo: $cho $jung $jong" }
        return (BASE + (l * 21 + v) * 28 + t).toChar()
    }
}
