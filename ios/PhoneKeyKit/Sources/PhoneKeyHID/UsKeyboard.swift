import HangulCore

/// HID keyboard usages (USB HID Usage Tables, page 0x07) for a US layout. Mirrors UsKeyboard.kt.
public enum UsKeyboard {
    public static let modLeftCtrl = 0x01
    public static let modLeftShift = 0x02
    public static let modLeftAlt = 0x04
    public static let modLeftGUI = 0x08

    public static let enter = 0x28
    public static let escape = 0x29
    public static let backspace = 0x2A
    public static let tab = 0x2B
    public static let space = 0x2C
    public static let capsLock = 0x39
    public static let f1 = 0x3A // F1–F12 are consecutive
    public static let printScreen = 0x46
    public static let insert = 0x49
    public static let home = 0x4A
    public static let pageUp = 0x4B
    public static let delete = 0x4C
    public static let end = 0x4D
    public static let pageDown = 0x4E
    public static let right = 0x4F
    public static let left = 0x50
    public static let down = 0x51
    public static let up = 0x52
    public static let numLock = 0x53
    public static let keypadSlash = 0x54 // then *, -, +, Enter, 1–9, 0, . in order
    public static let keypad1 = 0x59
    public static let keypad0 = 0x62
    public static let lang1 = 0x90 // 한/영
    public static let lang2 = 0x91 // 한자
    public static let leftCtrl = 0xE0
    public static let leftShift = 0xE1
    public static let leftAlt = 0xE2
    public static let leftGUI = 0xE3
    public static let rightShift = 0xE5

    public struct Usage: Equatable {
        public let modifiers: Int
        public let code: Int
    }

    public static func usage(for stroke: KeyStroke) -> Usage? {
        switch stroke {
        case .key(let c): return usage(for: c)
        case .hanEng: return Usage(modifiers: 0, code: lang1)
        case .backspace: return Usage(modifiers: 0, code: backspace)
        }
    }

    public static func usage(for c: Character) -> Usage? {
        guard let a = c.asciiValue else { return nil }
        switch a {
        case 0x61...0x7A: return Usage(modifiers: 0, code: 0x04 + Int(a - 0x61))
        case 0x41...0x5A: return Usage(modifiers: modLeftShift, code: 0x04 + Int(a - 0x41))
        case 0x31...0x39: return Usage(modifiers: 0, code: 0x1E + Int(a - 0x31))
        case 0x30: return Usage(modifiers: 0, code: 0x27)
        case 0x0A: return Usage(modifiers: 0, code: enter)
        case 0x09: return Usage(modifiers: 0, code: tab)
        case 0x20: return Usage(modifiers: 0, code: space)
        default: return symbols[c]
        }
    }

    private static let symbols: [Character: Usage] = {
        var map: [Character: Usage] = [:]
        func key(_ plain: Character, _ shifted: Character, _ code: Int) {
            map[plain] = Usage(modifiers: 0, code: code)
            map[shifted] = Usage(modifiers: modLeftShift, code: code)
        }
        key("-", "_", 0x2D)
        key("=", "+", 0x2E)
        key("[", "{", 0x2F)
        key("]", "}", 0x30)
        key("\\", "|", 0x31)
        key(";", ":", 0x33)
        key("'", "\"", 0x34)
        key("`", "~", 0x35)
        key(",", "<", 0x36)
        key(".", ">", 0x37)
        key("/", "?", 0x38)
        for (i, c) in "!@#$%^&*(".enumerated() { map[c] = Usage(modifiers: modLeftShift, code: 0x1E + i) }
        map[")"] = Usage(modifiers: modLeftShift, code: 0x27)
        return map
    }()
}

/// Input report bodies for report 1, without the report ID.
public enum KeyboardReport {
    public static func of(_ modifiers: Int, _ codes: [Int] = []) -> [UInt8] {
        var report = [UInt8](repeating: 0, count: 8)
        report[0] = UInt8(truncatingIfNeeded: modifiers)
        for (i, code) in codes.prefix(6).enumerated() { report[2 + i] = UInt8(truncatingIfNeeded: code) }
        return report
    }

    public static let release = of(0)

    /// Press and release for each keystroke, Shift going down first (ㄲ = Shift+R).
    public static func reports(for strokes: [KeyStroke]) -> [[UInt8]] {
        strokes.flatMap { stroke -> [[UInt8]] in
            guard let usage = UsKeyboard.usage(for: stroke) else { return [] }
            let press = of(usage.modifiers, [usage.code])
            return usage.modifiers != 0 ? [of(usage.modifiers), press, release] : [press, release]
        }
    }
}

/// Input report bodies for report 2, without the report ID.
public enum MouseReport {
    public static let left = 0x01
    public static let right = 0x02
    public static let middle = 0x04

    /// Largest movement one report can carry; larger moves take several reports.
    public static let maxDelta = 127

    /// Boot mouse byte order (buttons, X, Y, wheel) then pan; every value clamped to ±127.
    public static func of(buttons: Int, dx: Int = 0, dy: Int = 0, wheel: Int = 0, pan: Int = 0) -> [UInt8] {
        func clamp(_ v: Int) -> UInt8 { UInt8(bitPattern: Int8(max(-maxDelta, min(maxDelta, v)))) }
        return [UInt8(truncatingIfNeeded: buttons), clamp(dx), clamp(dy), clamp(wheel), clamp(pan)]
    }
}
