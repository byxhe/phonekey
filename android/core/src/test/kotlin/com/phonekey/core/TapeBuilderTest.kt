package com.phonekey.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class TapeBuilderTest {
    private data class Vector(val mode: InputMode, val text: String, val keys: String)

    private val vectors: List<Vector> =
        File(System.getProperty("spec.dir"), "hangul-vectors.txt").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line ->
                val (mode, text, keys) = line.split(" | ", limit = 3)
                Vector(
                    if (mode == "K") InputMode.KOREAN else InputMode.ENGLISH,
                    text.replace("\\n", "\n"),
                    keys,
                )
            }

    @Test
    fun sharedVectors() {
        check(vectors.isNotEmpty())
        for (v in vectors) {
            val tape = TapeBuilder.build(v.text, v.mode)
            assertEquals(v.keys, tape.strokes.label(), "keys for \"${v.text}\"")
            assertEquals(tape.text, ReceiverSimulator(v.mode).after(tape.strokes).text, "replay of \"${v.text}\"")
        }
    }

    @Test
    fun everySyllableRoundTrips() {
        for (code in 0xAC00..0xD7A3) {
            val s = code.toChar().toString()
            val tape = TapeBuilder.build(s, InputMode.KOREAN)
            assertEquals(s, ReceiverSimulator(InputMode.KOREAN).after(tape.strokes).text)
        }
    }

    @Test
    fun skipsCharactersWithoutKeys() {
        val tape = TapeBuilder.build("가漢나", InputMode.KOREAN)
        assertEquals("가나", tape.text)
        assertEquals(1, tape.skipped)
    }
}
