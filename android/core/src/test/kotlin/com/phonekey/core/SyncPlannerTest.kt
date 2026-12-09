package com.phonekey.core

import kotlin.test.Test
import kotlin.test.assertEquals

class SyncPlannerTest {
    /** Feeds successive editor states and returns what was sent for each. */
    private fun sends(vararg states: String, mode: InputMode = InputMode.KOREAN): List<String> {
        val planner = SyncPlanner(mode)
        return states.map { planner.update(it).label() }
    }

    @Test
    fun composingTextSendsOnlyNewKeys() {
        assertEquals(listOf("g", "k", "s"), sends("ㅎ", "하", "한"))
    }

    @Test
    fun dokkaebibulSendsOneKey() {
        assertEquals(listOf("g", "k", "s", "k"), sends("ㅎ", "하", "한", "하나"))
    }

    @Test
    fun fullSentence() {
        val states = listOf("ㅇ", "아", "안", "안ㄴ", "안녀", "안녕", "안녕ㅎ", "안녕하", "안녕핫", "안녕하세", "안녕하셍", "안녕하세요")
        assertEquals("dkssudgktpdy", sends(*states.toTypedArray()).joinToString(""))
    }

    @Test
    fun backspaceWhileComposing() {
        assertEquals(listOf("g", "k", "s", "⌫", "⌫", "⌫"), sends("ㅎ", "하", "한", "하", "ㅎ", ""))
    }

    @Test
    fun backspaceAcrossCommittedText() {
        assertEquals(listOf("dkssud␣", "⌫", "⌫"), sends("안녕 ", "안녕", "안"))
    }

    @Test
    fun recomposingAfterCommitRetypesTheSyllable() {
        // The receiver's 안 is committed, so ㅈ alone would give 안ㅈ; retype 안 to get 앉.
        assertEquals(listOf("dkssud␣", "⌫", "⌫", "⌫dksw"), sends("안녕 ", "안녕", "안", "앉"))
    }

    @Test
    fun consonantAfterCommittedSyllableStaysSeparate() {
        assertEquals(listOf("dkssud␣", "⌫", "⌫", "⇄⇄w"), sends("안녕 ", "안녕", "안", "안ㅈ"))
    }

    @Test
    fun mixedScriptsToggle() {
        assertEquals(listOf("⇄a", "␣", "⇄rk", "⌫⌫⇄", "⇄rk"), sends("a", "a ", "a 가", "a ", "a 가"))
    }

    @Test
    fun deletingEverythingKeepsTheReceiverMode() {
        assertEquals(listOf("⇄ab", "⌫", "⌫", "c"), sends("ab", "a", "", "c"))
    }

    @Test
    fun imeReplacingAWord() {
        // An autocorrecting IME swaps "teh" for "the".
        assertEquals(listOf("teh", "⌫⌫he"), sends("teh", "the", mode = InputMode.ENGLISH))
    }

    @Test
    fun unchangedTextSendsNothing() {
        assertEquals(listOf("gks", ""), sends("한", "한"))
    }

    @Test
    fun resetForgetsTheOldEditor() {
        val planner = SyncPlanner(InputMode.KOREAN)
        planner.update("a")
        assertEquals(InputMode.ENGLISH, planner.receiverMode)
        planner.reset()
        assertEquals("", planner.update("").label())
        assertEquals("b", planner.update("b").label())
    }
}
