package com.phonekey.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.view.HapticFeedbackConstants
import android.view.View
import com.phonekey.core.audio.ClickSynth
import java.io.File

/**
 * Key clicks and haptics for on-screen keys. Sound plays only when the phone's ringer is on
 * (not silent or vibrate); the mechanical skin gets a mechanical switch sound.
 */
class KeyFeedback(context: Context) {
    @Volatile var haptics = true
    @Volatile var sound = true
    @Volatile var mechanical = false

    private val audio = context.getSystemService(AudioManager::class.java)
    private val pool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val soft = pool.load(write(context, "soft", ClickSynth.soft()), 1)
    private val switch = pool.load(write(context, "mechanical", ClickSynth.mechanical()), 1)

    /** A key went down. */
    fun key(view: View) {
        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        click()
    }

    /** A mouse button: sounds like a key press, feels a bit firmer. */
    fun button(view: View) {
        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        click()
    }

    /** A small step, e.g. each cursor move while sliding on the space bar. */
    fun tick(view: View) {
        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun longPress(view: View) {
        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    private fun click() {
        if (!sound || audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        pool.play(if (mechanical) switch else soft, VOLUME, VOLUME, 1, 0, 1f)
    }

    private fun write(context: Context, name: String, pcm: ShortArray): String {
        val file = File(context.cacheDir, "$name.wav")
        file.writeBytes(ClickSynth.wav(pcm))
        return file.path
    }

    private companion object {
        const val MAX_STREAMS = 6
        const val VOLUME = 0.6f
    }
}
