/// One key press sent to the receiver. Mirrors android/core KeyStroke.kt.
public enum KeyStroke: Hashable {
    /// A key on a US layout, named by the ASCII character it types in English mode ("\n" is Enter).
    case key(Character)
    /// The Korean keyboard's 한/영 key (HID usage LANG1).
    case hanEng
    case backspace

    /// Compact notation used in logs and test vectors: ␣ space, ↵ Enter, ⇥ Tab, ⇄ 한/영, ⌫ Backspace.
    public var label: String {
        switch self {
        case .key(" "): return "␣"
        case .key("\n"): return "↵"
        case .key("\t"): return "⇥"
        case .key(let c): return String(c)
        case .hanEng: return "⇄"
        case .backspace: return "⌫"
        }
    }
}

public enum InputMode: Hashable {
    case korean, english

    public var toggled: InputMode { self == .korean ? .english : .korean }
}

extension Array where Element == KeyStroke {
    public var label: String { map(\.label).joined() }
}
