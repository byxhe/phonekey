package com.phonekey.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.phonekey.PhoneKeyApp
import com.phonekey.core.InputMode
import com.phonekey.core.KeyStroke
import com.phonekey.core.TapeBuilder
import com.phonekey.core.keyboard.KeyDef
import com.phonekey.core.keyboard.KeyKind
import com.phonekey.core.keyboard.KeyboardState
import com.phonekey.core.label
import com.phonekey.hid.HidStatus

/**
 * Everything typed on PhoneKey's keys goes through here, sent as physical key presses: the
 * receiver's own IME composes Hangul from them, like with a real keyboard.
 */
class KeyboardSession(private val app: PhoneKeyApp) {
    private val keys = KeyboardState()

    /** The receiver's input language as far as we know, for the key labels. */
    var receiverMode by mutableStateOf(InputMode.KOREAN)
        private set
    var activeModifiers by mutableIntStateOf(0)
        private set
    var sentLog by mutableStateOf("")
        private set
    var notice by mutableStateOf<String?>(null)

    fun keyDown(key: KeyDef) {
        when (key.kind) {
            KeyKind.FN_TOGGLE, KeyKind.PAGE, KeyKind.SPACER -> return
            KeyKind.HAN_ENG -> {
                // Alone, so a waiting Shift or Ctrl isn't used up and doesn't change what 한/영 does.
                receiverMode = receiverMode.toggled()
                send(listOf(KeyStroke.HanEng))
                return
            }
            else -> Unit
        }
        sendReports(keys.down(key))
        log(key)
        activeModifiers = keys.activeModifiers
    }

    fun keyUp(key: KeyDef) {
        if (key.code == 0 || key.kind == KeyKind.HAN_ENG) return
        sendReports(keys.up(key))
        activeModifiers = keys.activeModifiers
    }

    /** Lets go of every on-screen key, e.g. when the layout changes under the fingers. */
    fun releaseKeys() {
        sendReports(keys.releaseAll())
        activeModifiers = 0
    }

    /** The receiver is in [mode] right now (the user says so); nothing is sent. */
    fun selectReceiverMode(mode: InputMode) {
        receiverMode = mode
    }

    /** Test button: types [text] on the receiver. */
    fun sendTest(text: String) {
        val tape = TapeBuilder.build(text, receiverMode)
        val back = if (tape.endMode != receiverMode) listOf(KeyStroke.HanEng) else emptyList()
        send(tape.strokes + back)
    }

    private fun send(strokes: List<KeyStroke>) {
        if (strokes.isEmpty()) return
        warnIfDisconnected()
        app.sender.send(strokes)
        sentLog = (sentLog + strokes.label()).takeLast(LOG_LENGTH)
    }

    private fun sendReports(reports: List<ByteArray>) {
        if (reports.isEmpty()) return
        warnIfDisconnected()
        app.sender.sendReports(reports)
    }

    private fun log(key: KeyDef) {
        val label = if (key.kind == KeyKind.CHAR) key.label else "‹${key.label.ifEmpty { "Space" }}›"
        sentLog = (sentLog + label).takeLast(LOG_LENGTH)
    }

    private fun warnIfDisconnected() {
        notice = if (app.hid.status.value !is HidStatus.Connected) "수신기에 연결되어 있지 않아 전달되지 않았습니다" else null
    }

    private companion object {
        const val LOG_LENGTH = 80
    }
}
