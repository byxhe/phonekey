/// The keystrokes that make a receiver starting in some mode, with nothing composing, show `text`.
/// Characters with no key (emoji, Hanja, …) are dropped and counted in `skipped`.
public struct Tape {
    public let strokes: [KeyStroke]
    public let text: String
    public let endMode: InputMode
    public let skipped: Int
}

public enum TapeBuilder {
    /// Switching to English and back commits whatever the IME is composing without typing anything.
    private static let compositionBreak: [KeyStroke] = [.hanEng, .hanEng]

    public static func build(_ text: String, startMode: InputMode) -> Tape {
        var strokes: [KeyStroke] = []
        var receiver = ReceiverSimulator(mode: startMode)
        var shown = ""
        var skipped = 0
        for c in text {
            guard let keys = keys(for: c) else {
                skipped += 1
                continue
            }
            var next: [KeyStroke] = []
            if let mode = mode(for: c), mode != receiver.mode { next.append(.hanEng) }
            next += keys.map { .key($0) }

            let expected = shown + String(c)
            var result = receiver.after(next)
            if result.text != expected {
                // The IME would merge c into the previous syllable (committed 안 + ㅈ → 앉).
                next = compositionBreak + next
                result = receiver.after(next)
                if result.text != expected {
                    skipped += 1
                    continue
                }
            }
            shown = expected
            strokes += next
            receiver = result
        }
        return Tape(strokes: strokes, text: shown, endMode: receiver.mode, skipped: skipped)
    }

    private static func keys(for c: Character) -> String? {
        if Hangul.isSyllable(c) { return Dubeolsik.keys(forSyllable: c) }
        if Hangul.isJamo(c) { return Dubeolsik.keys(forJamo: c) }
        if c == "\n" || c == "\t" { return String(c) }
        if let a = c.asciiValue, (0x20...0x7E).contains(a) { return String(c) }
        return nil
    }

    /// The mode a character needs; digits, symbols and whitespace type the same in both.
    private static func mode(for c: Character) -> InputMode? {
        if Hangul.isSyllable(c) || Hangul.isJamo(c) { return .korean }
        if let a = c.asciiValue, (0x41...0x5A).contains(a) || (0x61...0x7A).contains(a) { return .english }
        return nil
    }
}
