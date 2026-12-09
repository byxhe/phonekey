package com.phonekey.core

import kotlin.test.Test
import kotlin.test.assertEquals

class ReceiverSimulatorTest {
    private fun keys(s: String) = s.map { KeyStroke.Key(it) }

    private fun backspaceSteps(typed: String): List<String> {
        val sim = ReceiverSimulator(InputMode.KOREAN).after(keys(typed))
        return buildList {
            add(sim.text)
            while (sim.text.isNotEmpty()) {
                sim.press(KeyStroke.Backspace)
                add(sim.text)
            }
        }
    }

    @Test
    fun composesAsTyped() {
        val sim = ReceiverSimulator(InputMode.KOREAN)
        val shown = "gks".map { sim.press(KeyStroke.Key(it)); sim.text }
        assertEquals(listOf("ㅎ", "하", "한"), shown)
    }

    @Test
    fun backspaceRemovesOneJamoWhileComposing() {
        assertEquals(listOf("한", "하", "ㅎ", ""), backspaceSteps("gks"))
        assertEquals(listOf("과", "고", "ㄱ", ""), backspaceSteps("rhk"))
        assertEquals(listOf("값", "갑", "가", "ㄱ", ""), backspaceSteps("rkqt"))
    }

    @Test
    fun backspaceAfterDokkaebibul() {
        // 하나: the ㄴ moved to the composing 나, and 하 was committed, so it goes in one press.
        assertEquals(listOf("하나", "하ㄴ", "하", ""), backspaceSteps("gksk"))
    }

    @Test
    fun committedTextLosesWholeCharacters() {
        val sim = ReceiverSimulator(InputMode.KOREAN).after(keys("gks rmf"))
        assertEquals("한 글", sim.text)
        repeat(3) { sim.press(KeyStroke.Backspace) } // ㄹ, ㅡ, ㄱ
        assertEquals("한 ", sim.text)
        sim.press(KeyStroke.Backspace)
        sim.press(KeyStroke.Backspace)
        assertEquals("", sim.text)
    }

    @Test
    fun hanEngCommitsAndSwitches() {
        val sim = ReceiverSimulator(InputMode.KOREAN).after(keys("gk") + KeyStroke.HanEng + keys("k"))
        assertEquals("하k", sim.text)
        assertEquals(InputMode.ENGLISH, sim.mode)
    }
}
