package com.phonekey.core

/**
 * Keeps the receiver's text equal to the sender's editor text.
 *
 * The sender's IME only tells us what its editor shows (ㅎ → 하 → 한), never which keys were
 * pressed. Because 두벌식 composition is deterministic, each state has one key tape, and
 * typing only ever extends the tape (g → gk → gks), so most updates send just the new keys.
 * Anything else (Backspace, IME corrections) is resolved by backspacing a model of the
 * receiver until it matches a prefix of the new tape, then typing the rest.
 */
class SyncPlanner(mode: InputMode) {
    private var startMode = mode
    private var sent: List<KeyStroke> = emptyList()
    private var receiver = ReceiverSimulator(mode)

    val receiverMode: InputMode get() = receiver.mode

    /** Characters in the last text that have no key and were not sent. */
    var skippedChars = 0
        private set

    /** Returns the keystrokes that turn the receiver's text into [text], the sender editor's full content. */
    fun update(text: String): List<KeyStroke> {
        if (text.isEmpty()) return clearAll()
        val tape = TapeBuilder.build(text, startMode)
        skippedChars = tape.skipped
        val target = tape.strokes
        val common = commonPrefixLength(sent, target)

        var strokes: List<KeyStroke>? = null
        if (common == sent.size) {
            val extra = target.subList(common, target.size).toList()
            if (receiver.after(extra).text == tape.text) strokes = extra
        }
        val result = strokes ?: rewind(target, common, tape.text)
        result.forEach(receiver::press)
        sent = target
        return result
    }

    /** Starts tracking a new, empty editor. The receiver keeps its text; only the model is cleared. */
    fun reset(mode: InputMode = receiver.mode) {
        startMode = mode
        sent = emptyList()
        receiver = ReceiverSimulator(mode)
    }

    /** Deletes everything, then starts over in whatever mode the receiver is in: no needless 한/영. */
    private fun clearAll(): List<KeyStroke> {
        val strokes = ArrayList<KeyStroke>()
        while (receiver.text.isNotEmpty()) {
            receiver.press(KeyStroke.Backspace)
            strokes += KeyStroke.Backspace
        }
        skippedChars = 0
        reset()
        return strokes
    }

    private fun rewind(target: List<KeyStroke>, common: Int, expected: String): List<KeyStroke> {
        // Receiver states reached by typing a prefix of the new tape, longest first.
        val prefixes = ArrayList<Pair<Int, ReceiverSimulator>>()
        val replay = ReceiverSimulator(startMode)
        val from = maxOf(0, common - REWIND_WINDOW)
        for (j in 0..common) {
            if (j == 0 || j >= from) prefixes += j to replay.copy()
            if (j < common) replay.press(target[j])
        }
        prefixes.reverse()

        val probe = receiver.copy()
        var backspaces = 0
        while (true) {
            for ((j, prefix) in prefixes) {
                if (prefix.text != probe.text) continue
                val rest = ArrayList<KeyStroke>()
                if (prefix.mode != probe.mode) {
                    if (probe.isComposing) continue
                    rest += KeyStroke.HanEng
                }
                rest += target.subList(j, target.size)
                // Same text can still differ in what is composing, so check the outcome.
                if (probe.after(rest).text == expected) return backspaces(backspaces) + rest
            }
            if (probe.text.isEmpty()) break
            probe.press(KeyStroke.Backspace)
            backspaces++
        }
        val toggle = if (probe.mode != startMode) listOf(KeyStroke.HanEng) else emptyList()
        return backspaces(backspaces) + toggle + target
    }

    private fun backspaces(n: Int): List<KeyStroke> = List(n) { KeyStroke.Backspace }

    private fun commonPrefixLength(a: List<KeyStroke>, b: List<KeyStroke>): Int {
        val n = minOf(a.size, b.size)
        var i = 0
        while (i < n && a[i] == b[i]) i++
        return i
    }

    private companion object {
        /** How far back a rewind looks for a matching prefix before retyping more. */
        const val REWIND_WINDOW = 64
    }
}
