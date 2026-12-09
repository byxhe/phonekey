/// Models what the receiving device shows as it gets our keystrokes: an IME composing 두벌식
/// from a physical keyboard the way Windows and Samsung Keyboard do. Mirrors ReceiverSimulator.kt.
public struct ReceiverSimulator {
    public private(set) var mode: InputMode
    private var committed = ""
    private var cho: Character?
    private var jung: Character?
    private var jong: Character?
    /// Jamo typed into the syllable being composed, in order; Backspace removes the last one.
    private var keys: [Character] = []

    public init(mode: InputMode) {
        self.mode = mode
    }

    public var isComposing: Bool { !keys.isEmpty }

    public var text: String { committed + composing }

    /// This receiver after it gets `strokes`.
    public func after(_ strokes: [KeyStroke]) -> ReceiverSimulator {
        var sim = self
        strokes.forEach { sim.press($0) }
        return sim
    }

    public mutating func press(_ stroke: KeyStroke) {
        switch stroke {
        case .key(let ch):
            if mode == .korean, let jamo = Dubeolsik.jamo(for: ch) {
                type(jamo)
            } else {
                commit()
                committed.append(ch)
            }
        case .hanEng:
            commit()
            mode = mode.toggled
        case .backspace:
            backspace()
        }
    }

    private mutating func backspace() {
        if !keys.isEmpty {
            let remaining = keys.dropLast()
            clearSyllable()
            remaining.forEach { type($0) }
        } else if !committed.isEmpty {
            committed.removeLast()
        }
    }

    private mutating func type(_ jamo: Character) {
        if Hangul.isVowel(jamo) { typeVowel(jamo) } else { typeConsonant(jamo) }
    }

    private mutating func typeConsonant(_ c: Character) {
        if keys.isEmpty {
            cho = c
        } else if jung == nil {
            // Only an initial so far; two consonants can form a cluster on their own (ㄱ + ㅅ → ㄳ).
            if let cluster = Hangul.combineFinal(cho!, c) { cho = cluster } else { startSyllable(c) }
        } else if cho == nil {
            startSyllable(c) // a lone vowel takes no final
        } else if let t = jong {
            if let cluster = Hangul.combineFinal(t, c) { jong = cluster } else { startSyllable(c) }
        } else if Hangul.canBeFinal(c) {
            jong = c
        } else {
            startSyllable(c)
        }
        keys.append(c)
    }

    private mutating func typeVowel(_ v: Character) {
        if keys.isEmpty {
            jung = v
        } else if jung == nil {
            // A lone cluster like ㄳ gives its second consonant to the new syllable.
            if let split = Hangul.finalPairs[cho!] {
                cho = split.first
                commit()
                cho = split.second
                keys.append(split.second)
            }
            jung = v
        } else if let t = jong {
            // 도깨비불: the final (or the second half of a compound final) starts the next syllable.
            let split = Hangul.finalPairs[t]
            let moved = split?.second ?? t
            jong = split?.first
            commit()
            cho = moved
            keys.append(moved)
            jung = v
        } else if let combined = Hangul.combineVowel(jung!, v) {
            jung = combined
        } else {
            commit()
            jung = v
        }
        keys.append(v)
    }

    private mutating func startSyllable(_ c: Character) {
        commit()
        cho = c
    }

    private mutating func commit() {
        committed += composing
        clearSyllable()
    }

    private mutating func clearSyllable() {
        cho = nil
        jung = nil
        jong = nil
        keys.removeAll()
    }

    private var composing: String {
        switch (cho, jung) {
        case let (l?, v?): return String(Hangul.compose(l, v, jong))
        case let (l?, nil): return String(l)
        case let (nil, v?): return String(v)
        default: return ""
        }
    }
}
