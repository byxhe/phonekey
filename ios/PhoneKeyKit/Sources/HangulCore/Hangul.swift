/// Unicode Hangul syllable arithmetic over compatibility jamo (U+3131–U+3163).
public enum Hangul {
    private static let base: UInt32 = 0xAC00
    private static let last: UInt32 = 0xD7A3
    private static let cho = Array("ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ")
    private static let jung = Array("ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ")
    /// Finals in Unicode order without the leading "no final", so a final's index is its position + 1.
    private static let jong = Array("ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ")

    struct Pair: Hashable {
        let first: Character
        let second: Character
    }

    /// Compound vowels and the two simple vowels typed to build them.
    static let vowelPairs: [Character: Pair] = [
        "ㅘ": Pair(first: "ㅗ", second: "ㅏ"), "ㅙ": Pair(first: "ㅗ", second: "ㅐ"), "ㅚ": Pair(first: "ㅗ", second: "ㅣ"),
        "ㅝ": Pair(first: "ㅜ", second: "ㅓ"), "ㅞ": Pair(first: "ㅜ", second: "ㅔ"), "ㅟ": Pair(first: "ㅜ", second: "ㅣ"),
        "ㅢ": Pair(first: "ㅡ", second: "ㅣ"),
    ]

    /// Compound finals and the two simple consonants typed to build them.
    static let finalPairs: [Character: Pair] = [
        "ㄳ": Pair(first: "ㄱ", second: "ㅅ"), "ㄵ": Pair(first: "ㄴ", second: "ㅈ"), "ㄶ": Pair(first: "ㄴ", second: "ㅎ"),
        "ㄺ": Pair(first: "ㄹ", second: "ㄱ"), "ㄻ": Pair(first: "ㄹ", second: "ㅁ"), "ㄼ": Pair(first: "ㄹ", second: "ㅂ"),
        "ㄽ": Pair(first: "ㄹ", second: "ㅅ"), "ㄾ": Pair(first: "ㄹ", second: "ㅌ"), "ㄿ": Pair(first: "ㄹ", second: "ㅍ"),
        "ㅀ": Pair(first: "ㄹ", second: "ㅎ"), "ㅄ": Pair(first: "ㅂ", second: "ㅅ"),
    ]

    private static let vowelCombos = Dictionary(uniqueKeysWithValues: vowelPairs.map { ($1, $0) })
    private static let finalCombos = Dictionary(uniqueKeysWithValues: finalPairs.map { ($1, $0) })

    struct Parts {
        let cho: Character
        let jung: Character
        let jong: Character?
    }

    private static func scalar(_ c: Character) -> UInt32? {
        c.unicodeScalars.count == 1 ? c.unicodeScalars.first!.value : nil
    }

    public static func isSyllable(_ c: Character) -> Bool { scalar(c).map { (base...last).contains($0) } ?? false }

    public static func isJamo(_ c: Character) -> Bool { scalar(c).map { (0x3131...0x3163).contains($0) } ?? false }

    static func isVowel(_ c: Character) -> Bool { scalar(c).map { (0x314F...0x3163).contains($0) } ?? false }

    static func canBeFinal(_ c: Character) -> Bool { jong.contains(c) }

    static func combineVowel(_ a: Character, _ b: Character) -> Character? { vowelCombos[Pair(first: a, second: b)] }

    static func combineFinal(_ a: Character, _ b: Character) -> Character? { finalCombos[Pair(first: a, second: b)] }

    static func decompose(_ c: Character) -> Parts {
        let i = Int(scalar(c)! - base)
        let t = i % 28
        return Parts(cho: cho[i / 588], jung: jung[(i % 588) / 28], jong: t == 0 ? nil : jong[t - 1])
    }

    static func compose(_ l: Character, _ v: Character, _ t: Character?) -> Character {
        let li = cho.firstIndex(of: l)!
        let vi = jung.firstIndex(of: v)!
        let ti = t.map { jong.firstIndex(of: $0)! + 1 } ?? 0
        return Character(Unicode.Scalar(base + UInt32((li * 21 + vi) * 28 + ti))!)
    }
}

/// The standard 두벌식 layout: which US-layout key types which jamo.
public enum Dubeolsik {
    private static let jamoByKey: [Character: Character] = [
        "q": "ㅂ", "w": "ㅈ", "e": "ㄷ", "r": "ㄱ", "t": "ㅅ",
        "y": "ㅛ", "u": "ㅕ", "i": "ㅑ", "o": "ㅐ", "p": "ㅔ",
        "a": "ㅁ", "s": "ㄴ", "d": "ㅇ", "f": "ㄹ", "g": "ㅎ",
        "h": "ㅗ", "j": "ㅓ", "k": "ㅏ", "l": "ㅣ",
        "z": "ㅋ", "x": "ㅌ", "c": "ㅊ", "v": "ㅍ",
        "b": "ㅠ", "n": "ㅜ", "m": "ㅡ",
        "Q": "ㅃ", "W": "ㅉ", "E": "ㄸ", "R": "ㄲ", "T": "ㅆ",
        "O": "ㅒ", "P": "ㅖ",
    ]
    private static let keyByJamo = Dictionary(uniqueKeysWithValues: jamoByKey.map { ($1, $0) })

    /// The jamo a key types in Korean mode; Shift on a key without a double jamo types the plain one.
    public static func jamo(for key: Character) -> Character? {
        jamoByKey[key] ?? jamoByKey[Character(key.lowercased())]
    }

    /// Keys for a simple or compound jamo, e.g. ㅘ → "hk", ㄳ → "rt".
    public static func keys(forJamo jamo: Character) -> String? {
        if let key = keyByJamo[jamo] { return String(key) }
        guard let pair = Hangul.vowelPairs[jamo] ?? Hangul.finalPairs[jamo] else { return nil }
        return String([keyByJamo[pair.first]!, keyByJamo[pair.second]!])
    }

    /// Keys for a syllable, e.g. 값 → "rkqt".
    public static func keys(forSyllable c: Character) -> String {
        let parts = Hangul.decompose(c)
        return keys(forJamo: parts.cho)! + keys(forJamo: parts.jung)! + (parts.jong.map { keys(forJamo: $0)! } ?? "")
    }
}
