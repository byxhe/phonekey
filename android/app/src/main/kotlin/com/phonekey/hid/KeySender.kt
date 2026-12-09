package com.phonekey.hid

import com.phonekey.core.KeyStroke
import com.phonekey.core.hid.KeyboardReport
import com.phonekey.core.hid.ReportDescriptor
import com.phonekey.core.hid.UsKeyboard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Sends keyboard reports to the receiver in order, paced so the host doesn't drop any. */
class KeySender(private val hid: HidDeviceController) {
    private val queue = Channel<ByteArray>(Channel.UNLIMITED)

    /** The receiver is a Mac: 한/영 is Ctrl+Space there (its default input-source shortcut). */
    @Volatile var mac = false

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            for (report in queue) {
                hid.sendReport(ReportDescriptor.KEYBOARD_ID, report)
                delay(REPORT_INTERVAL_MS)
            }
        }
    }

    /** Types each keystroke as a press and release. */
    fun send(strokes: List<KeyStroke>) {
        for (stroke in strokes) {
            val usage = if (stroke == KeyStroke.HanEng) hanEng() else UsKeyboard.usageFor(stroke) ?: continue
            // Shift goes down first so the receiver's IME sees it before the key (ㄲ = Shift+R).
            if (usage.modifiers != 0) queue.trySend(KeyboardReport.of(usage.modifiers))
            queue.trySend(KeyboardReport.of(usage.modifiers, usage.code))
            queue.trySend(KeyboardReport.RELEASE)
        }
    }

    private fun hanEng() =
        if (mac) UsKeyboard.Usage(UsKeyboard.MOD_LEFT_CTRL, UsKeyboard.SPACE) else UsKeyboard.Usage(0, UsKeyboard.LANG1)

    /** Sends ready-made reports, e.g. from on-screen keys held down. */
    fun sendReports(reports: List<ByteArray>) {
        reports.forEach { queue.trySend(it) }
    }

    private companion object {
        /** Tune on real devices: lower is snappier, too low and hosts start missing keys. */
        const val REPORT_INTERVAL_MS = 8L
    }
}
