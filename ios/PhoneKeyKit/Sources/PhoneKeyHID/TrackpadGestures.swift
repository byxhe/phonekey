import Foundation

public enum PointerAction: Equatable {
    case move(dx: Double, dy: Double)
    /// Finger movement while scrolling, not yet in wheel steps.
    case scroll(dx: Double, dy: Double)
    case click(Int)
    case press(Int)
    case release(Int)
    /// Three fingers swept sideways: +1 to the right, -1 to the left.
    case swipe(Int)
}

/// Notices several fingers swept sideways together. Mirrors MultiFingerSwipe in TrackpadGestures.kt.
public struct MultiFingerSwipe {
    private let fingers: Int
    private let distance: Double
    private var start: [Int: (x: Double, y: Double)] = [:]
    private var now: [Int: (x: Double, y: Double)] = [:]
    /// The gesture had enough fingers at some point; its touches aren't typing or pointing.
    public private(set) var engaged = false
    /// The swipe happened in this gesture.
    public private(set) var fired = false

    public init(fingers: Int = 3, distance: Double) {
        self.fingers = fingers
        self.distance = distance
    }

    /// Returns true once the gesture has enough fingers to be a swipe.
    public mutating func down(_ id: Int, x: Double, y: Double) -> Bool {
        if start.isEmpty {
            engaged = false
            fired = false
        }
        start[id] = (x, y)
        now[id] = (x, y)
        if start.count >= fingers { engaged = true }
        return engaged
    }

    /// The swipe direction the first time the fingers have moved far enough sideways.
    public mutating func move(_ id: Int, x: Double, y: Double) -> Int? {
        guard start[id] != nil else { return nil }
        now[id] = (x, y)
        guard engaged, !fired, start.count >= fingers else { return nil }
        let n = Double(start.count)
        let dx = start.keys.reduce(0.0) { $0 + now[$1]!.x - start[$1]!.x } / n
        let dy = start.keys.reduce(0.0) { $0 + now[$1]!.y - start[$1]!.y } / n
        if abs(dx) < distance || abs(dx) < abs(dy) * 1.5 { return nil }
        fired = true
        return dx > 0 ? 1 : -1
    }

    public mutating func up(_ id: Int) {
        start.removeValue(forKey: id)
        now.removeValue(forKey: id)
    }
}

/// Laptop-style touchpad gestures. Mirrors TrackpadGestures.kt: one finger moves, tap = left click,
/// two-finger tap = right, three = middle, two-finger drag scrolls, long press then move drags.
/// Call `tick` regularly while fingers are down so a long press is noticed without movement.
public struct TrackpadGestures {
    private let touchSlop: Double
    private let tapTimeout: TimeInterval
    private let longPress: TimeInterval

    private var points: [Int: (x: Double, y: Double)] = [:]
    private var startTime: TimeInterval = 0
    private var maxPoints = 0
    private var travelled = 0.0
    private var longPressPossible = false
    private var dragging = false
    private var swipe: MultiFingerSwipe

    public init(touchSlop: Double, tapTimeout: TimeInterval = 0.25, longPress: TimeInterval = 0.45, swipeDistance: Double? = nil) {
        self.touchSlop = touchSlop
        self.tapTimeout = tapTimeout
        self.longPress = longPress
        swipe = MultiFingerSwipe(fingers: 3, distance: swipeDistance ?? touchSlop * 8)
    }

    public mutating func down(_ id: Int, x: Double, y: Double, time: TimeInterval) -> [PointerAction] {
        if points.isEmpty {
            startTime = time
            maxPoints = 0
            travelled = 0
            longPressPossible = true
        } else {
            longPressPossible = false
        }
        points[id] = (x, y)
        maxPoints = max(maxPoints, points.count)
        _ = swipe.down(id, x: x, y: y)
        return []
    }

    public mutating func move(_ id: Int, x: Double, y: Double) -> [PointerAction] {
        guard let p = points[id] else { return [] }
        let dx = x - p.x
        let dy = y - p.y
        if dx == 0 && dy == 0 { return [] }
        points[id] = (x, y)
        travelled += (dx * dx + dy * dy).squareRoot()
        if travelled > touchSlop { longPressPossible = false }
        if let direction = swipe.move(id, x: x, y: y) { return [.swipe(direction)] }
        switch points.count {
        case 1: return [.move(dx: dx, dy: dy)]
        case 2: return [.scroll(dx: dx / 2, dy: dy / 2)]
        default: return []
        }
    }

    public mutating func up(_ id: Int, time: TimeInterval) -> [PointerAction] {
        guard points.removeValue(forKey: id) != nil else { return [] }
        swipe.up(id)
        guard points.isEmpty else { return [] }
        if dragging {
            dragging = false
            return [.release(MouseReport.left)]
        }
        let isTap = time - startTime <= tapTimeout && travelled <= touchSlop * Double(maxPoints) && !swipe.fired
        guard isTap else { return [] }
        switch maxPoints {
        case 1: return [.click(MouseReport.left)]
        case 2: return [.click(MouseReport.right)]
        default: return [.click(MouseReport.middle)]
        }
    }

    public mutating func tick(time: TimeInterval) -> [PointerAction] {
        guard longPressPossible, !dragging, points.count == 1, time - startTime >= longPress else { return [] }
        longPressPossible = false
        dragging = true
        return [.press(MouseReport.left)]
    }

    public mutating func cancel() -> [PointerAction] {
        points.removeAll()
        longPressPossible = false
        guard dragging else { return [] }
        dragging = false
        return [.release(MouseReport.left)]
    }
}

public enum PointerAcceleration {
    /// `speed` in points per millisecond; returns the gain for a delta at that speed.
    public static func gain(speed: Double, sensitivity: Double) -> Double { sensitivity * (0.6 + min(speed, 4) * 0.6) }
}

/// Collects movement between reports; fractions carry over. Button changes are never merged.
public struct MouseAccumulator {
    /// Content follows the fingers, as on a phone or a Mac.
    public var naturalScroll = true
    public var scrollStep = 14.0

    private var buttonStates: [Int] = []
    private var buttons = 0
    private var queuedButtons = 0
    private var dx = 0.0, dy = 0.0, wheel = 0.0, pan = 0.0

    public init() {}

    public mutating func move(dx: Double, dy: Double) {
        self.dx += dx
        self.dy += dy
    }

    public mutating func scroll(dx: Double, dy: Double) {
        let sign = naturalScroll ? 1.0 : -1.0
        // HID wheel +1 scrolls up; AC Pan +1 scrolls right.
        wheel += sign * dy / scrollStep
        pan -= sign * dx / scrollStep
    }

    public mutating func press(_ button: Int) { queue(queuedButtons | button) }

    public mutating func release(_ button: Int) { queue(queuedButtons & ~button) }

    public mutating func click(_ button: Int) {
        press(button)
        release(button)
    }

    private mutating func queue(_ state: Int) {
        queuedButtons = state
        buttonStates.append(state)
    }

    /// The next report to send, or nil when nothing changed.
    public mutating func nextReport() -> [UInt8]? {
        let change = buttonStates.isEmpty ? nil : buttonStates.removeFirst()
        if let change { buttons = change }
        // What doesn't fit in one report (±127) goes out in the next.
        func fit(_ v: Double) -> Int { max(-MouseReport.maxDelta, min(MouseReport.maxDelta, Int(v))) }
        let x = fit(dx), y = fit(dy), w = fit(wheel), p = fit(pan)
        if change == nil && x == 0 && y == 0 && w == 0 && p == 0 { return nil }
        dx -= Double(x)
        dy -= Double(y)
        wheel -= Double(w)
        pan -= Double(p)
        return MouseReport.of(buttons: buttons, dx: x, dy: y, wheel: w, pan: p)
    }
}
