package com.phonekey.core.audio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClickSynthTest {
    @Test
    fun soundsAreShortAndAudible() {
        for (pcm in listOf(ClickSynth.soft(), ClickSynth.mechanical())) {
            assertTrue(pcm.size < ClickSynth.RATE / 5)
            assertTrue(pcm.maxOf { kotlin.math.abs(it.toInt()) } > 3000)
        }
    }

    @Test
    fun wavHeader() {
        val wav = ClickSynth.wav(ShortArray(10))
        assertEquals(64, wav.size)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
    }
}
