import PhoneKeyHID
import UIKit

/// On-screen keys. Mirrors KeyboardView.kt: modifiers, arrows and other function keys go down on
/// touch and stay down while held; characters type when the finger lifts, so a three-finger swipe
/// over the keys can be told apart from typing; sliding on the space bar moves the text cursor.
final class KeysView: UIView {
    var onDown: ((KeyDef) -> Void)?
    var onUp: ((KeyDef) -> Void)?
    /// Three fingers swept sideways: +1 right, -1 left.
    var onSwipe: ((Int) -> Void)?
    var feedback: KeyFeedback?

    var layout: KeyLayout {
        didSet {
            releaseAll()
            setNeedsLayout()
            setNeedsDisplay()
        }
    }
    var skin = Skin.basic { didSet { if skin != oldValue { setNeedsDisplay() } } }
    /// Show jamo as the main label: the receiver is in Korean mode.
    var koreanLabels = true { didSet { if koreanLabels != oldValue { setNeedsDisplay() } } }
    var activeModifiers = 0 { didSet { if activeModifiers != oldValue { setNeedsDisplay() } } }
    var fnOn = false { didSet { if fnOn != oldValue { setNeedsDisplay() } } }
    var capsOn = false { didSet { if capsOn != oldValue { setNeedsDisplay() } } }
    /// Space between keycaps.
    var keyGap: CGFloat = 2.5 { didSet { setNeedsDisplay() } }

    private enum Touch {
        /// A character: typed when the finger lifts.
        case tap(Int)
        /// Sent down on touch, up on release.
        case hold(Int)
        /// The space bar: a space on release, or cursor keys while sliding.
        case slide(Int, CursorSlide)
        /// Part of a swipe gesture: does nothing.
        case ignored
    }

    private var cells: [(key: KeyDef, rect: CGRect)] = []
    private var touchState: [ObjectIdentifier: Touch] = [:]
    private var touchIDs: [ObjectIdentifier: Int] = [:]
    private var nextTouchID = 0
    private var swipe = MultiFingerSwipe(fingers: 3, distance: 70)

    private static let slideStart = 12.0
    private static let slideStepX = 10.0
    private static let slideStepY = 28.0

    init(layout: KeyLayout) {
        self.layout = layout
        super.init(frame: .zero)
        isMultipleTouchEnabled = true
        contentMode = .redraw
    }

    required init?(coder: NSCoder) { fatalError("not used") }

    override func layoutSubviews() {
        super.layoutSubviews()
        let unitX = bounds.width / layout.maxUnits
        let unitY = bounds.height / layout.heightUnits
        cells = layout.placed.map { p in
            (p.key, CGRect(x: p.x * unitX, y: p.y * unitY, width: p.width * unitX, height: p.height * unitY))
        }
        setNeedsDisplay()
    }

    private func id(_ touch: UITouch) -> Int {
        let key = ObjectIdentifier(touch)
        if let id = touchIDs[key] { return id }
        nextTouchID += 1
        touchIDs[key] = nextTouchID
        return nextTouchID
    }

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
        for touch in touches {
            let p = touch.location(in: self)
            let key = ObjectIdentifier(touch)
            if swipe.down(id(touch), x: p.x, y: p.y) {
                ignoreAll()
                touchState[key] = .ignored
                continue
            }
            guard let i = cells.firstIndex(where: { $0.rect.contains(p) }), cells[i].key.kind != .spacer else { continue }
            let k = cells[i].key
            feedback?.key()
            if k.code == UsKeyboard.space {
                touchState[key] = .slide(i, CursorSlide(startSlop: Self.slideStart, stepX: Self.slideStepX, stepY: Self.slideStepY, x: p.x, y: p.y))
            } else if k.kind == .char {
                touchState[key] = .tap(i)
            } else {
                onDown?(k)
                touchState[key] = .hold(i)
            }
        }
        setNeedsDisplay()
    }

    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {
        for touch in touches {
            let p = touch.location(in: self)
            if let direction = swipe.move(id(touch), x: p.x, y: p.y) { onSwipe?(direction) }
            let key = ObjectIdentifier(touch)
            guard case .slide(let i, var slide) = touchState[key] else { continue }
            for code in slide.move(x: p.x, y: p.y) {
                let arrow = KeyLayouts.arrow(code)
                onDown?(arrow)
                onUp?(arrow)
                feedback?.tick()
            }
            touchState[key] = .slide(i, slide)
        }
    }

    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        for touch in touches {
            let key = ObjectIdentifier(touch)
            swipe.up(id(touch))
            touchIDs.removeValue(forKey: key)
            switch touchState.removeValue(forKey: key) {
            case .tap(let i): tap(cells[i].key)
            case .hold(let i): onUp?(cells[i].key)
            case .slide(let i, let slide): if !slide.isSliding { tap(cells[i].key) }
            case .ignored, nil: break
            }
        }
        setNeedsDisplay()
    }

    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
        for touch in touches {
            let key = ObjectIdentifier(touch)
            swipe.up(id(touch))
            touchIDs.removeValue(forKey: key)
            if case .hold(let i) = touchState.removeValue(forKey: key) { onUp?(cells[i].key) }
        }
        setNeedsDisplay()
    }

    override func willMove(toWindow newWindow: UIWindow?) {
        super.willMove(toWindow: newWindow)
        if newWindow == nil { releaseAll() }
    }

    private func tap(_ key: KeyDef) {
        onDown?(key)
        onUp?(key)
    }

    /// A swipe began: nothing its fingers touched types; held keys let go.
    private func ignoreAll() {
        for (key, state) in touchState {
            if case .hold(let i) = state { onUp?(cells[i].key) }
            touchState[key] = .ignored
        }
        setNeedsDisplay()
    }

    private func releaseAll() {
        for state in touchState.values {
            if case .hold(let i) = state, i < cells.count { onUp?(cells[i].key) }
        }
        touchState.removeAll()
    }

    private var pressedIndices: Set<Int> {
        Set(touchState.values.compactMap { state -> Int? in
            switch state {
            case .tap(let i), .hold(let i), .slide(let i, _): return i
            case .ignored: return nil
            }
        })
    }

    override func draw(_ rect: CGRect) {
        skin.background.setFill()
        UIRectFill(bounds)
        let pressed = pressedIndices
        let gap = keyGap
        for (i, cell) in cells.enumerated() {
            let key = cell.key
            if key.kind == .spacer { continue }
            let isPressed = pressed.contains(i)
            let (face, side) = colors(key)
            let box = cell.rect.insetBy(dx: gap, dy: gap)
            // The keycap sits `lift` above the plate and sinks when pressed.
            let lift = isPressed ? skin.depth * 0.25 : skin.depth
            side.setFill()
            UIBezierPath(roundedRect: box, cornerRadius: skin.radius).fill()
            let cap = CGRect(x: box.minX, y: box.minY + skin.depth - lift, width: box.width, height: box.height - skin.depth)
            (isPressed ? skin.keyPressed : face).setFill()
            UIBezierPath(roundedRect: cap, cornerRadius: skin.radius).fill()
            if skin.dish {
                let inset = min(cap.width, cap.height) * 0.12
                UIColor.white.withAlphaComponent(0.18).setFill()
                UIBezierPath(roundedRect: CGRect(x: cap.minX + inset, y: cap.minY + inset * 0.6, width: cap.width - 2 * inset, height: cap.height - 2 * inset), cornerRadius: skin.radius).fill()
            }
            if skin.rgb {
                let glow = UIColor(hue: cell.rect.midX / max(bounds.width, 1), saturation: 0.85, brightness: 1, alpha: 1)
                if isPressed {
                    glow.withAlphaComponent(0.33).setFill()
                    UIBezierPath(roundedRect: cap, cornerRadius: skin.radius).fill()
                }
                glow.setStroke()
                let edge = UIBezierPath(roundedRect: cap, cornerRadius: skin.radius)
                edge.lineWidth = 1.2
                edge.stroke()
            }
            if isActive(key) {
                skin.accent.setStroke()
                let edge = UIBezierPath(roundedRect: cap.insetBy(dx: 1, dy: 1), cornerRadius: skin.radius)
                edge.lineWidth = 2.5
                edge.stroke()
            }
            drawLabels(key, in: cap)
        }
    }

    private func drawLabels(_ key: KeyDef, in cap: CGRect) {
        let shift = activeModifiers & 0x22 != 0
        let special = key.code == UsKeyboard.enter || key.code == UsKeyboard.escape
        let main = special ? skin.specialText : skin.keyText
        let big = min(cap.height * 0.46, cap.width * 0.6)
        let small = big * 0.5
        if key.kind == .char, let jamo = key.jamo {
            let latin = shift != capsOn ? key.label : key.label.lowercased()
            let korean = String(shift ? key.shiftJamo ?? jamo : jamo)
            if koreanLabels {
                centered(korean, in: cap, size: big, color: main)
                corner(latin, in: cap, size: small, top: true)
            } else {
                centered(latin, in: cap, size: big, color: main)
                corner(korean, in: cap, size: small, top: false)
            }
        } else if key.kind == .char, let shifted = key.shiftLabel {
            centered(shift ? shifted : key.label, in: cap, size: big * 0.9, color: main)
            corner(shift ? key.label : shifted, in: cap, size: small, top: true)
        } else if key.code == UsKeyboard.space {
            return
        } else if let hint = key.hint {
            centered(key.label, in: cap, size: big * 0.62, color: main)
            corner(hint, in: cap, size: small * 0.8, top: false)
        } else {
            centered(key.label, in: cap, size: big * 0.62, color: main)
        }
    }

    private func centered(_ text: String, in cap: CGRect, size: CGFloat, color: UIColor) {
        var font = UIFont.systemFont(ofSize: size, weight: .semibold)
        var s = (text as NSString).size(withAttributes: [.font: font])
        if s.width > cap.width * 0.86 {
            font = font.withSize(size * cap.width * 0.86 / s.width)
            s = (text as NSString).size(withAttributes: [.font: font])
        }
        (text as NSString).draw(at: CGPoint(x: cap.midX - s.width / 2, y: cap.midY - s.height / 2), withAttributes: [.font: font, .foregroundColor: color])
    }

    private func corner(_ text: String, in cap: CGRect, size: CGFloat, top: Bool) {
        let attrs: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: size, weight: .semibold), .foregroundColor: skin.keySubText]
        let s = (text as NSString).size(withAttributes: attrs)
        let pad = cap.width * 0.12
        let origin = top ? CGPoint(x: cap.minX + pad, y: cap.minY + pad * 0.5) : CGPoint(x: cap.maxX - pad - s.width, y: cap.maxY - pad * 0.5 - s.height)
        (text as NSString).draw(at: origin, withAttributes: attrs)
    }

    private func colors(_ key: KeyDef) -> (UIColor, UIColor) {
        if key.code == UsKeyboard.enter || key.code == UsKeyboard.escape { return (skin.specialFace, skin.specialSide) }
        if key.kind == .char || key.code == UsKeyboard.space { return (skin.keyFace, skin.keySide) }
        return (skin.modFace, skin.modSide)
    }

    private func isActive(_ key: KeyDef) -> Bool {
        (key.modifierBit != 0 && activeModifiers & key.modifierBit != 0) ||
            (key.kind == .fnToggle && fnOn) ||
            (key.code == UsKeyboard.capsLock && capsOn)
    }
}
