/// Keeps the receiver's text equal to the sender's editor text. Mirrors SyncPlanner.kt, which
/// explains the approach: diff key tapes, not Unicode, and rewind a receiver model on deletions.
public struct SyncPlanner {
    /// How far back a rewind looks for a matching prefix before retyping more.
    private static let rewindWindow = 64

    private var startMode: InputMode
    private var sent: [KeyStroke] = []
    private var receiver: ReceiverSimulator

    /// Characters in the last text that have no key and were not sent.
    public private(set) var skippedChars = 0

    public init(mode: InputMode) {
        startMode = mode
        receiver = ReceiverSimulator(mode: mode)
    }

    public var receiverMode: InputMode { receiver.mode }

    /// Returns the keystrokes that turn the receiver's text into `text`, the sender editor's full content.
    public mutating func update(_ text: String) -> [KeyStroke] {
        if text.isEmpty { return clearAll() }
        let tape = TapeBuilder.build(text, startMode: startMode)
        skippedChars = tape.skipped
        let target = tape.strokes
        let common = zip(sent, target).prefix { $0 == $1 }.count

        var strokes: [KeyStroke]?
        if common == sent.count {
            let extra = Array(target[common...])
            if receiver.after(extra).text == tape.text { strokes = extra }
        }
        let result = strokes ?? rewind(target, common: common, expected: tape.text)
        result.forEach { receiver.press($0) }
        sent = target
        return result
    }

    /// Starts tracking a new, empty editor. The receiver keeps its text; only the model is cleared.
    public mutating func reset(mode: InputMode? = nil) {
        startMode = mode ?? receiver.mode
        sent = []
        receiver = ReceiverSimulator(mode: startMode)
    }

    /// Deletes everything, then starts over in whatever mode the receiver is in: no needless 한/영.
    private mutating func clearAll() -> [KeyStroke] {
        var strokes: [KeyStroke] = []
        while !receiver.text.isEmpty {
            receiver.press(.backspace)
            strokes.append(.backspace)
        }
        skippedChars = 0
        reset()
        return strokes
    }

    private func rewind(_ target: [KeyStroke], common: Int, expected: String) -> [KeyStroke] {
        // Receiver states reached by typing a prefix of the new tape, longest first.
        var prefixes: [(Int, ReceiverSimulator)] = []
        var replay = ReceiverSimulator(mode: startMode)
        let from = max(0, common - Self.rewindWindow)
        for j in 0...common {
            if j == 0 || j >= from { prefixes.append((j, replay)) }
            if j < common { replay.press(target[j]) }
        }
        prefixes.reverse()

        var probe = receiver
        var backspaces = 0
        while true {
            for (j, prefix) in prefixes where prefix.text == probe.text {
                var rest: [KeyStroke] = []
                if prefix.mode != probe.mode {
                    if probe.isComposing { continue }
                    rest.append(.hanEng)
                }
                rest += target[j...]
                // Same text can still differ in what is composing, so check the outcome.
                if probe.after(rest).text == expected {
                    return Array(repeating: .backspace, count: backspaces) + rest
                }
            }
            if probe.text.isEmpty { break }
            probe.press(.backspace)
            backspaces += 1
        }
        let toggle: [KeyStroke] = probe.mode != startMode ? [.hanEng] : []
        return Array(repeating: .backspace, count: backspaces) + toggle + target
    }
}
