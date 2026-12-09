import HangulCore

/// Mirrors KeyLayout.kt.
public enum KeyKind: Hashable {
    /// Types a character: letters, digits, symbols.
    case char
    case modifier
    /// Any other key the receiver gets: Esc, arrows, F-keys, Enter, Space, …
    case function
    /// Sends 한/영 and switches the labels between jamo and Latin.
    case hanEng
    /// App-only keys that send nothing.
    case fnToggle
    /// Shows another page of the same keyboard: `KeyDef.page` is the page to show.
    case page
    /// Empty space that offsets a row, as on a phone keyboard's middle row.
    case spacer
}

public struct KeyDef: Hashable {
    public var label: String
    /// HID usage; 0 for app-only keys.
    public var code: Int
    /// In key units; a letter key is 1.
    public var width: Double
    public var kind: KeyKind
    public var shiftLabel: String?
    public var jamo: Character?
    public var shiftJamo: Character?
    /// Modifiers this key always sends, e.g. Shift for a "@" key on a symbols page.
    public var modifiers: Int
    /// For `.page` keys: the page they show (0 is letters).
    public var page: Int
    /// A small second label, e.g. "Home" under a keypad 7.
    public var hint: String?

    public init(_ label: String, _ code: Int, width: Double = 1, kind: KeyKind = .function,
                shiftLabel: String? = nil, jamo: Character? = nil, shiftJamo: Character? = nil,
                modifiers: Int = 0, page: Int = 0, hint: String? = nil) {
        self.label = label
        self.code = code
        self.width = width
        self.kind = kind
        self.shiftLabel = shiftLabel
        self.jamo = jamo
        self.shiftJamo = shiftJamo
        self.modifiers = modifiers
        self.page = page
        self.hint = hint
    }

    /// This key's bit in the report's modifier byte, or 0.
    public var modifierBit: Int { (0xE0...0xE7).contains(code) ? 1 << (code - 0xE0) : 0 }
}

/// A key and its place on the layout's grid, in key units.
public struct PlacedKey: Hashable {
    public var key: KeyDef
    public var x: Double
    public var y: Double
    public var width: Double
    public var height: Double

    public init(_ key: KeyDef, _ x: Double, _ y: Double, width: Double? = nil, height: Double = 1) {
        self.key = key
        self.x = x
        self.y = y
        self.width = width ?? key.width
        self.height = height
    }
}

/// Keys on a key-unit grid: rows (short rows pushed right when `alignEnd`), or freely placed keys.
public struct KeyLayout {
    public let rows: [[KeyDef]]
    public let alignEnd: Bool
    private let free: [PlacedKey]?

    public init(rows: [[KeyDef]], alignEnd: Bool = false) {
        self.rows = rows
        self.alignEnd = alignEnd
        free = nil
    }

    private init(free: [PlacedKey]) {
        rows = []
        alignEnd = false
        self.free = free
    }

    public static func free(_ keys: [PlacedKey]) -> KeyLayout { KeyLayout(free: keys) }

    public var maxUnits: Double {
        if let free { return free.map { $0.x + $0.width }.max() ?? 1 }
        return rows.map { $0.reduce(0) { $0 + $1.width } }.max() ?? 1
    }

    public var heightUnits: Double {
        if let free { return free.map { $0.y + $0.height }.max() ?? 1 }
        return Double(rows.count)
    }

    /// Every key where it's drawn.
    public var placed: [PlacedKey] {
        if let free { return free }
        let total = maxUnits
        return rows.enumerated().flatMap { i, row -> [PlacedKey] in
            var x = alignEnd ? total - row.reduce(0) { $0 + $1.width } : 0
            return row.map { key in
                defer { x += key.width }
                return PlacedKey(key, x, Double(i))
            }
        }
    }

    /// Cuts every row at its middle: a key across it goes to the side holding more of it (right on
    /// a tie); Space is cut in two.
    public func split() -> (KeyLayout, KeyLayout) {
        var left: [[KeyDef]] = []
        var right: [[KeyDef]] = []
        for row in rows {
            let half = row.reduce(0) { $0 + $1.width } / 2
            var l: [KeyDef] = []
            var r: [KeyDef] = []
            var x = 0.0
            for key in row {
                let end = x + key.width
                if end <= half + 0.01 {
                    l.append(key)
                } else if x >= half - 0.01 {
                    r.append(key)
                } else if key.code == UsKeyboard.space {
                    var a = key, b = key
                    a.width = half - x
                    b.width = end - half
                    l.append(a)
                    r.append(b)
                } else if half - x > end - half {
                    l.append(key)
                } else {
                    r.append(key)
                }
                x = end
            }
            left.append(l)
            right.append(r)
        }
        return (KeyLayout(rows: left), KeyLayout(rows: right, alignEnd: true))
    }

    /// The same keys for a Mac: Option and Command take Win's and Alt's places, as on Apple keyboards.
    public func forMac() -> KeyLayout {
        func mac(_ key: KeyDef) -> KeyDef {
            var k = key
            switch key.code {
            case UsKeyboard.leftCtrl: k.label = "⌃"
            case UsKeyboard.leftGUI: k.label = "⌥"; k.code = UsKeyboard.leftAlt
            case UsKeyboard.leftAlt: k.label = "⌘"; k.code = UsKeyboard.leftGUI
            default: break
            }
            return k
        }
        if let free { return .free(free.map { var p = $0; p.key = mac(p.key); return p }) }
        return KeyLayout(rows: rows.map { $0.map(mac) }, alignEnd: alignEnd)
    }
}

public enum KeyLayouts {
    private static func letter(_ c: Character) -> KeyDef {
        let jamo = Dubeolsik.jamo(for: c)
        let shifted = Dubeolsik.jamo(for: Character(c.uppercased()))
        return KeyDef(c.uppercased(), UsKeyboard.usage(for: c)!.code, kind: .char,
                      jamo: jamo, shiftJamo: shifted == jamo ? nil : shifted)
    }

    private static func symbol(_ plain: Character, _ shifted: Character, width: Double = 1) -> KeyDef {
        KeyDef(String(plain), UsKeyboard.usage(for: plain)!.code, width: width, kind: .char, shiftLabel: String(shifted))
    }

    /// A key that types `c` by itself, with Shift if the US layout needs it ("@" is Shift+2).
    private static func direct(_ c: Character) -> KeyDef {
        let usage = UsKeyboard.usage(for: c)!
        return KeyDef(String(c), usage.code, kind: .char, modifiers: usage.modifiers)
    }

    private static func directs(_ s: String) -> [KeyDef] { s.map(direct) }
    private static func key(_ label: String, _ code: Int, _ width: Double = 1) -> KeyDef { KeyDef(label, code, width: width) }
    private static func mod(_ label: String, _ code: Int, _ width: Double = 1) -> KeyDef { KeyDef(label, code, width: width, kind: .modifier) }
    private static func hanEng(_ width: Double = 1) -> KeyDef { KeyDef("한/영", UsKeyboard.lang1, width: width, kind: .hanEng) }
    private static func spacer(_ width: Double) -> KeyDef { KeyDef("", 0, width: width, kind: .spacer) }
    private static func page(_ label: String, _ page: Int, _ width: Double) -> KeyDef { KeyDef(label, 0, width: width, kind: .page, page: page) }
    private static func space(_ width: Double) -> KeyDef { key("", UsKeyboard.space, width) }
    private static func letters(_ s: String) -> [KeyDef] { s.map(letter) }

    private static let digits = zip("1234567890", "!@#$%^&*()").map { symbol($0, $1) }
    private static let fKeys = (1...12).map { key("F\($0)", UsKeyboard.f1 + $0 - 1) }
    private static let arrowsRow = [key("←", UsKeyboard.left), key("↓", UsKeyboard.down), key("→", UsKeyboard.right)]
    private static let fnToggle = KeyDef("Fn", 0, kind: .fnToggle)

    /// Arrow keys sent while sliding on the space bar.
    public static func arrow(_ code: Int) -> KeyDef {
        switch code {
        case UsKeyboard.left: return key("←", code)
        case UsKeyboard.right: return key("→", code)
        case UsKeyboard.up: return key("↑", code)
        default: return key("↓", code)
        }
    }

    // MARK: Landscape

    /// A 15-unit PC layout with a function row.
    public static let full = KeyLayout(rows: [
        [key("Esc", UsKeyboard.escape)] + fKeys + [key("Ins", UsKeyboard.insert), key("Del", UsKeyboard.delete)],
        [symbol("`", "~")] + digits + [symbol("-", "_"), symbol("=", "+"), key("⌫", UsKeyboard.backspace, 2)],
        [key("Tab", UsKeyboard.tab, 1.5)] + letters("qwertyuiop") + [symbol("[", "{"), symbol("]", "}"), symbol("\\", "|", width: 1.5)],
        [key("Caps", UsKeyboard.capsLock, 1.75)] + letters("asdfghjkl") + [symbol(";", ":"), symbol("'", "\""), key("Enter", UsKeyboard.enter, 2.25)],
        [mod("Shift", UsKeyboard.leftShift, 2.25)] + letters("zxcvbnm") +
            [symbol(",", "<"), symbol(".", ">"), symbol("/", "?"), key("↑", UsKeyboard.up), mod("Shift", UsKeyboard.rightShift, 1.75)],
        [mod("Ctrl", UsKeyboard.leftCtrl, 1.25), mod("Win", UsKeyboard.leftGUI), mod("Alt", UsKeyboard.leftAlt, 1.25),
         space(6), hanEng(1.5), key("한자", UsKeyboard.lang2)] + arrowsRow,
    ])

    /// `full` split for a trackpad in the middle, function row included.
    public static let splitLeft = KeyLayout(rows: [
        [key("Esc", UsKeyboard.escape)] + Array(fKeys.prefix(5)),
        [symbol("`", "~")] + Array(digits.prefix(5)),
        [key("Tab", UsKeyboard.tab, 1.5)] + letters("qwert"),
        [key("Caps", UsKeyboard.capsLock, 1.75)] + letters("asdfg"),
        [mod("Shift", UsKeyboard.leftShift, 2.25)] + letters("zxcvb"),
        [mod("Ctrl", UsKeyboard.leftCtrl, 1.25), mod("Win", UsKeyboard.leftGUI), mod("Alt", UsKeyboard.leftAlt, 1.25), space(3.75)],
    ])

    public static let splitRight = KeyLayout(rows: [
        Array(fKeys.suffix(7)) + [key("Del", UsKeyboard.delete, 1.75)],
        Array(digits.suffix(5)) + [symbol("-", "_"), symbol("=", "+"), key("⌫", UsKeyboard.backspace, 1.75)],
        letters("yuiop") + [symbol("[", "{"), symbol("]", "}"), symbol("\\", "|", width: 1.25)],
        letters("hjkl") + [symbol(";", ":"), symbol("'", "\""), key("Enter", UsKeyboard.enter, 1.75)],
        letters("nm") + [symbol(",", "<"), symbol(".", ">"), symbol("/", "?"), key("↑", UsKeyboard.up), mod("Shift", UsKeyboard.rightShift, 1.25)],
        [space(2.25), hanEng(1.25)] + arrowsRow + [key("한자", UsKeyboard.lang2)],
    ], alignEnd: true)

    /// A phone-style keyboard with a number row; page 1 is `phoneSymbols`. 11 units wide.
    public static let phoneLetters = KeyLayout(rows: [
        [key("Esc", UsKeyboard.escape)] + digits,
        letters("qwertyuiop") + [key("⌫", UsKeyboard.backspace)],
        [spacer(0.5)] + letters("asdfghjkl") + [key("Enter", UsKeyboard.enter, 1.5)],
        [mod("Shift", UsKeyboard.leftShift)] + letters("zxcvbnm") + [symbol(",", "<"), symbol(".", ">"), mod("Shift", UsKeyboard.rightShift)],
        phoneBottom(page("?123", 1, 1.25)),
    ])

    /// Every ASCII symbol plus navigation keys.
    public static let phoneSymbols = KeyLayout(rows: [
        [key("Tab", UsKeyboard.tab)] + directs("`~!@#$%^&*"),
        directs("()-_=+[]{}") + [key("⌫", UsKeyboard.backspace)],
        directs("\\|;:'\"<>/?") + [key("Enter", UsKeyboard.enter)],
        [mod("Shift", UsKeyboard.leftShift)] + directs(",.") + [
            key("Home", UsKeyboard.home), key("End", UsKeyboard.end), key("PgUp", UsKeyboard.pageUp),
            key("PgDn", UsKeyboard.pageDown), key("Ins", UsKeyboard.insert), key("Del", UsKeyboard.delete),
            key("PrtSc", UsKeyboard.printScreen), key("Esc", UsKeyboard.escape),
        ],
        phoneBottom(page("ABC", 0, 1.25)),
    ])

    /// The phone keyboards' bottom row: modifiers on the left, 한/영 at the right end; arrows are on Fn.
    private static func phoneBottom(_ pageKey: KeyDef) -> [KeyDef] {
        [pageKey, mod("Ctrl", UsKeyboard.leftCtrl), mod("Win", UsKeyboard.leftGUI), mod("Alt", UsKeyboard.leftAlt), space(5), hanEng(1.75)]
    }

    public static let splitPhoneLetters = phoneLetters.split()
    public static let splitPhoneSymbols = phoneSymbols.split()

    /// What Fn shows in landscape, on every layout: modifiers and F-keys on the left, then the
    /// navigation block and a keypad, like the right side of a full-size PC keyboard.
    private static let functionLeft: [PlacedKey] = {
        let row = 5.0 / 4 // four rows in the height the right side fits five into
        var keys: [PlacedKey] = []
        for (i, k) in [key("Esc", UsKeyboard.escape), key("Tab", UsKeyboard.tab), mod("Shift", UsKeyboard.leftShift), mod("Ctrl", UsKeyboard.leftCtrl)].enumerated() {
            keys.append(PlacedKey(k, 0, Double(i) * row, width: 1.25, height: row))
        }
        for (i, k) in fKeys.enumerated() {
            keys.append(PlacedKey(k, 1.25 + Double(i % 4), Double(i / 4) * row, height: row))
        }
        for (c, k) in [mod("Win", UsKeyboard.leftGUI), mod("Alt", UsKeyboard.leftAlt), key("한자", UsKeyboard.lang2), space(1)].enumerated() {
            keys.append(PlacedKey(k, 1.25 + Double(c), 3 * row, height: row))
        }
        return keys
    }()

    private static let functionRight: [PlacedKey] = {
        var keys: [PlacedKey] = []
        for (c, k) in [key("Ins", UsKeyboard.insert), key("Home", UsKeyboard.home), key("PgUp", UsKeyboard.pageUp)].enumerated() {
            keys.append(PlacedKey(k, Double(c), 0))
        }
        for (c, k) in [key("Del", UsKeyboard.delete), key("End", UsKeyboard.end), key("PgDn", UsKeyboard.pageDown)].enumerated() {
            keys.append(PlacedKey(k, Double(c), 1))
        }
        keys.append(PlacedKey(key("↑", UsKeyboard.up), 1, 3))
        for (c, k) in arrowsRow.enumerated() { keys.append(PlacedKey(k, Double(c), 4)) }

        let n = 3.5
        let slash = UsKeyboard.keypadSlash
        keys.append(PlacedKey(key("Num", UsKeyboard.numLock), n, 0))
        for (i, l) in ["/", "*", "-"].enumerated() { keys.append(PlacedKey(KeyDef(l, slash + i), n + 1 + Double(i), 0)) }
        keys.append(PlacedKey(KeyDef("+", slash + 3), n + 3, 1, height: 2))
        keys.append(PlacedKey(KeyDef("Enter", slash + 4), n + 3, 3, height: 2))
        // Keypad 1–9 run bottom row first; the hints are what they do with Num Lock off.
        let hints = ["End", "↓", "PgDn", "←", nil, "→", "Home", "↑", "PgUp"]
        for d in 1...9 {
            keys.append(PlacedKey(KeyDef("\(d)", UsKeyboard.keypad1 + d - 1, hint: hints[d - 1]), n + Double((d - 1) % 3), Double(3 - (d - 1) / 3)))
        }
        keys.append(PlacedKey(KeyDef("0", UsKeyboard.keypad0, hint: "Ins"), n, 4, width: 2))
        keys.append(PlacedKey(KeyDef(".", UsKeyboard.keypad0 + 1, hint: "Del"), n + 2, 4))
        return keys
    }()

    public static let function: KeyLayout = {
        let offset = (functionLeft.map { $0.x + $0.width }.max() ?? 0) + 0.5
        return .free(functionLeft + functionRight.map { var p = $0; p.x += offset; return p })
    }()

    /// `function` cut between the F-keys and the navigation block.
    public static let splitFunction = (KeyLayout.free(functionLeft), KeyLayout.free(functionRight))

    // MARK: Portrait

    /// The main portrait keyboard, laid out like Gboard's 두벌식. Pages 1 and 2 are symbols. 10 units wide.
    public static let gboardLetters = KeyLayout(rows: [
        letters("qwertyuiop"),
        [spacer(0.5)] + letters("asdfghjkl") + [spacer(0.5)],
        [mod("Shift", UsKeyboard.leftShift, 1.5)] + letters("zxcvbnm") + [key("⌫", UsKeyboard.backspace, 1.5)],
        gboardBottom(page("?123", 1, 1.5)),
    ])

    /// `gboardLetters` with a number row on top, like Gboard's number row setting.
    public static let gboardLettersNumbers = KeyLayout(rows: [digits] + gboardLetters.rows)

    public static let gboardSymbols = KeyLayout(rows: [
        directs("1234567890"),
        directs("@#$_&-+()/"),
        [page("=\\<", 2, 1.5)] + directs("*\"':;!?") + [key("⌫", UsKeyboard.backspace, 1.5)],
        gboardBottom(page("ABC", 0, 1.5)),
    ])

    public static let gboardSymbols2 = KeyLayout(rows: [
        directs("~`|\\{}[]<>"),
        directs("^%=_-+@#$&"),
        [page("?123", 1, 1.5)] + directs("*\"':;!?") + [key("⌫", UsKeyboard.backspace, 1.5)],
        gboardBottom(page("ABC", 0, 1.5)),
    ])

    private static func gboardBottom(_ pageKey: KeyDef) -> [KeyDef] {
        [pageKey, direct(","), hanEng(), space(4), direct("."), key("Enter", UsKeyboard.enter, 1.5)]
    }

    /// Portrait, above the main keyboard. Fn sits in the same place on both pages.
    public static let special = KeyLayout(rows: [
        [key("Esc", UsKeyboard.escape), key("Tab", UsKeyboard.tab), mod("Ctrl", UsKeyboard.leftCtrl), mod("Alt", UsKeyboard.leftAlt),
         mod("Win", UsKeyboard.leftGUI), key("Ins", UsKeyboard.insert), key("Del", UsKeyboard.delete), key("Home", UsKeyboard.home),
         key("End", UsKeyboard.end), fnToggle],
        [hanEng(1.5), mod("Shift", UsKeyboard.leftShift, 1.5), key("PgUp", UsKeyboard.pageUp), key("PgDn", UsKeyboard.pageDown),
         key("←", UsKeyboard.left), key("↑", UsKeyboard.up), key("↓", UsKeyboard.down), key("→", UsKeyboard.right),
         key("PrtSc", UsKeyboard.printScreen)],
    ])

    /// `special` with Fn on.
    public static let specialFn = KeyLayout(rows: [
        Array(fKeys.prefix(9)) + [fnToggle],
        Array(fKeys.suffix(3)) + [mod("Ctrl", UsKeyboard.leftCtrl), mod("Alt", UsKeyboard.leftAlt), mod("Shift", UsKeyboard.leftShift),
                                   key("←", UsKeyboard.left), key("↑", UsKeyboard.up), key("↓", UsKeyboard.down), key("→", UsKeyboard.right)],
    ])
}
