package com.phonekey.core.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Key sounds made on the fly, so the app ships no audio files: 16-bit mono PCM at [RATE]. */
object ClickSynth {
    const val RATE = 44100

    /** A short, soft tick like a phone keyboard's. */
    fun soft(): ShortArray = render(0.02) { t, noise ->
        val env = exp(-t / 0.0022)
        (noise * 0.55 + sin(2 * PI * 3400 * t) * 0.45) * env * 0.45
    }

    /** A mechanical switch: a sharp click, then the keycap bottoming out with a low "thock". */
    fun mechanical(): ShortArray = render(0.09) { t, noise ->
        val click = exp(-t / 0.0007) * noise * 0.9
        val b = t - 0.011
        val bottom = if (b < 0) 0.0 else exp(-b / 0.005) * noise * 0.45 +
            exp(-b / 0.018) * (sin(2 * PI * 190 * b) * 0.5 + sin(2 * PI * 540 * b) * 0.22)
        (click + bottom) * 0.7
    }

    private inline fun render(seconds: Double, sample: (t: Double, noise: Double) -> Double): ShortArray {
        val random = Random(7)
        var last = 0.0
        return ShortArray((seconds * RATE).toInt()) { i ->
            // Differenced white noise: brighter, like plastic hitting plastic.
            val white = random.nextDouble(-1.0, 1.0)
            val noise = (white - last) / 2
            last = white
            (sample(i.toDouble() / RATE, noise).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    /** A WAV file holding [pcm]. */
    fun wav(pcm: ShortArray): ByteArray {
        val data = pcm.size * 2
        val out = java.nio.ByteBuffer.allocate(44 + data).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        out.put("RIFF".toByteArray()).putInt(36 + data).put("WAVE".toByteArray())
        out.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        out.put("data".toByteArray()).putInt(data)
        pcm.forEach { out.putShort(it) }
        return out.array()
    }
}
