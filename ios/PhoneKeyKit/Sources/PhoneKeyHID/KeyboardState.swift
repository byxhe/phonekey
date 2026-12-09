/// Turns on-screen key presses into keyboard reports. Mirrors KeyboardState.kt: a modifier held with
/// one finger applies while another taps a key; tapped alone it waits for the next key; tapped
/// again while waiting it is sent by itself and cleared.
public struct KeyboardState {
    /// Keys down, in order, with the modifiers each always sends.
    private var pressed: [(code: Int, modifiers: Int)] = []
    /// Modifier bits physically held.
    private var held = 0
    /// Held modifiers already sent along with a key; releasing them must reach the receiver.
    private var heldUsed = 0
    /// One-shot modifiers waiting for the next key.
    public private(set) var latched = 0

    public init() {}

    /// Modifiers the next key would get.
    public var activeModifiers: Int { held | latched }

    public mutating func down(_ key: KeyDef) -> [[UInt8]] {
        let bit = key.modifierBit
        if bit != 0 {
            held |= bit
            return []
        }
        guard key.code != 0 else { return [] }
        if !pressed.contains(where: { $0.code == key.code }) { pressed.append((key.code, key.modifiers)) }
        heldUsed |= held
        return [report()]
    }

    public mutating func up(_ key: KeyDef) -> [[UInt8]] {
        let bit = key.modifierBit
        if bit != 0 {
            held &= ~bit
            if heldUsed & bit != 0 {
                heldUsed &= ~bit
                return [report()]
            }
            if latched & bit != 0 {
                latched &= ~bit
                return [KeyboardReport.of(bit | currentModifiers), report()]
            }
            latched |= bit
            return []
        }
        guard key.code != 0, let i = pressed.firstIndex(where: { $0.code == key.code }) else { return [] }
        pressed.remove(at: i)
        if pressed.isEmpty { latched = 0 }
        return [report()]
    }

    /// Presses and releases `code` with the active modifiers plus `extraModifiers`, using up one-shot ones.
    public mutating func tap(_ code: Int, extraModifiers: Int = 0) -> [[UInt8]] {
        heldUsed |= held
        let press = KeyboardReport.of(held | latched | extraModifiers | keyModifiers, pressed.map(\.code) + [code])
        latched = 0
        return [press, report()]
    }

    public mutating func releaseAll() -> [[UInt8]] {
        pressed.removeAll()
        held = 0
        heldUsed = 0
        latched = 0
        return [KeyboardReport.release]
    }

    private var currentModifiers: Int { (held & heldUsed) | (pressed.isEmpty ? 0 : latched) }
    private var keyModifiers: Int { pressed.reduce(0) { $0 | $1.modifiers } }

    private func report() -> [UInt8] { KeyboardReport.of(currentModifiers | keyModifiers, pressed.map(\.code)) }
}

/// Sliding a finger held on the space bar moves the text cursor, as on Gboard. Mirrors CursorSlide.kt.
public struct CursorSlide {
    private let startSlop: Double
    private let stepX: Double
    private let stepY: Double
    private var origin = (x: 0.0, y: 0.0)
    private var anchor = (x: 0.0, y: 0.0)
    public private(set) var isSliding = false

    public init(startSlop: Double, stepX: Double, stepY: Double, x: Double, y: Double) {
        self.startSlop = startSlop
        self.stepX = stepX
        self.stepY = stepY
        origin = (x, y)
    }

    /// Arrow key usages to send for the finger now at (`x`, `y`).
    public mutating func move(x: Double, y: Double) -> [Int] {
        if !isSliding {
            if abs(x - origin.x) < startSlop && abs(y - origin.y) < startSlop { return [] }
            isSliding = true
            anchor = origin
        }
        var keys: [Int] = []
        while x - anchor.x >= stepX { keys.append(UsKeyboard.right); anchor.x += stepX }
        while anchor.x - x >= stepX { keys.append(UsKeyboard.left); anchor.x -= stepX }
        while y - anchor.y >= stepY { keys.append(UsKeyboard.down); anchor.y += stepY }
        while anchor.y - y >= stepY { keys.append(UsKeyboard.up); anchor.y -= stepY }
        return keys
    }
}
