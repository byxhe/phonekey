import PhoneKeyHID
import UIKit

/// A laptop touchpad; see TrackpadGestures. As an `overlay` it lies see-through over the keys.
/// UIKit sends each touch to the view it began in, so this works with one finger holding the 🖱
/// switch elsewhere.
final class TrackpadUIView: UIView {
    weak var model: AppModel?
    var sensitivity = 1.0
    var skin = Skin.basic { didSet { if skin != oldValue { setNeedsDisplay() } } }
    var overlay = false { didSet { setNeedsDisplay() } }
    var overlayHint = "" { didSet { setNeedsDisplay() } }
    /// Three fingers swept sideways: +1 right, -1 left.
    var onSwipe: ((Int) -> Void)?

    private var gestures = TrackpadGestures(touchSlop: 8)
    private var ids: [ObjectIdentifier: Int] = [:]
    private var lastTime: [ObjectIdentifier: TimeInterval] = [:]
    private var nextID = 0
    private var ticker: Timer?

    /// Mouse counts per point of finger travel at 1× gain.
    private static let countsPerPoint = 2.0

    override init(frame: CGRect) {
        super.init(frame: frame)
        isMultipleTouchEnabled = true
        contentMode = .redraw
        backgroundColor = .clear
    }

    required init?(coder: NSCoder) { fatalError("not used") }

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
        for touch in touches {
            let p = touch.location(in: self)
            let key = ObjectIdentifier(touch)
            ids[key] = nextID
            lastTime[key] = touch.timestamp
            apply(gestures.down(nextID, x: p.x, y: p.y, time: touch.timestamp))
            nextID += 1
        }
        if ticker == nil {
            ticker = Timer.scheduledTimer(timeInterval: 0.05, target: self, selector: #selector(tick), userInfo: nil, repeats: true)
        }
    }

    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {
        for touch in touches {
            let key = ObjectIdentifier(touch)
            guard let id = ids[key] else { continue }
            let dt = max(touch.timestamp - (lastTime[key] ?? touch.timestamp), 0.001)
            lastTime[key] = touch.timestamp
            let p = touch.location(in: self)
            for action in gestures.move(id, x: p.x, y: p.y) {
                if case let .move(dx, dy) = action {
                    let speed = (dx * dx + dy * dy).squareRoot() / (dt * 1000)
                    let gain = PointerAcceleration.gain(speed: speed, sensitivity: sensitivity) * Self.countsPerPoint
                    model?.mouseMove(dx: dx * gain, dy: dy * gain)
                } else {
                    apply([action])
                }
            }
        }
    }

    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        for touch in touches {
            let key = ObjectIdentifier(touch)
            lastTime.removeValue(forKey: key)
            if let id = ids.removeValue(forKey: key) { apply(gestures.up(id, time: touch.timestamp)) }
        }
        if ids.isEmpty { stopTicker() }
    }

    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
        ids.removeAll()
        lastTime.removeAll()
        stopTicker()
        apply(gestures.cancel())
    }

    private func stopTicker() {
        ticker?.invalidate()
        ticker = nil
    }

    /// Notices a long press while the finger doesn't move. Touch timestamps use the same clock.
    @objc private func tick() {
        apply(gestures.tick(time: ProcessInfo.processInfo.systemUptime))
    }

    private func apply(_ actions: [PointerAction]) {
        for action in actions {
            switch action {
            case let .move(dx, dy): model?.mouseMove(dx: dx * Self.countsPerPoint * sensitivity, dy: dy * Self.countsPerPoint * sensitivity)
            case let .scroll(dx, dy): model?.mouseScroll(dx: dx, dy: dy)
            case let .click(button):
                model?.mouseClick(button)
                model?.feedback.button()
            case let .press(button):
                model?.mousePress(button)
                model?.feedback.longPress()
            case let .release(button): model?.mouseRelease(button)
            case let .swipe(direction):
                model?.feedback.longPress()
                onSwipe?(direction)
            }
        }
    }

    override func draw(_ rect: CGRect) {
        let pad = bounds.insetBy(dx: 1.5, dy: 1.5)
        let path = UIBezierPath(roundedRect: pad, cornerRadius: 16)
        (overlay ? skin.padFace.withAlphaComponent(0.35) : skin.padFace).setFill()
        path.fill()
        (overlay ? skin.accent : skin.padEdge).setStroke()
        path.lineWidth = overlay ? 2.5 : (skin.rgb ? 2 : 1.2)
        path.stroke()

        let lines: [(String, CGFloat, UIColor)] = overlay
            ? [("트랙패드 모드", 18, skin.onBackground), (overlayHint, 12, skin.padText)]
            : [("트랙패드", 15, skin.padText), ("탭 클릭 · 두 손가락 탭 우클릭", 11, skin.padText), ("두 손가락 스크롤 · 길게 눌러 드래그", 11, skin.padText)]
        guard pad.height > 90 else { return }
        var y = pad.midY - 22
        for (line, size, color) in lines {
            var font = UIFont.systemFont(ofSize: size)
            var s = (line as NSString).size(withAttributes: [.font: font])
            if s.width > pad.width * 0.9 {
                font = font.withSize(size * pad.width * 0.9 / s.width)
                s = (line as NSString).size(withAttributes: [.font: font])
            }
            (line as NSString).draw(at: CGPoint(x: pad.midX - s.width / 2, y: y), withAttributes: [.font: font, .foregroundColor: color])
            y += s.height + 4
        }
    }
}
