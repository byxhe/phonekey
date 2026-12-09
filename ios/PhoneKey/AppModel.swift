import Foundation
import HangulCore
import PhoneKeyHID
import SwiftUI

enum AppScreen { case settings, keyboard, mouse }

enum LandscapeLayout: String, CaseIterable {
    case splitFull, splitPhone, full, phone

    var label: String {
        switch self {
        case .splitFull: return "분할 풀키보드"
        case .splitPhone: return "분할 폰키보드"
        case .full: return "풀키보드"
        case .phone: return "폰키보드"
        }
    }

    var shortLabel: String {
        switch self {
        case .splitFull: return "분할풀"
        case .splitPhone: return "분할폰"
        case .full: return "풀"
        case .phone: return "폰"
        }
    }

    var next: LandscapeLayout {
        let all = Self.allCases
        return all[(all.firstIndex(of: self)! + 1) % all.count]
    }
}

/// Where the landscape trackpad sits; a three-finger swipe steps through these in order.
enum TrackpadPlacement: String, CaseIterable {
    case right, center, none

    var label: String {
        switch self {
        case .right: return "오른쪽"
        case .center: return "가운데(키보드 분할)"
        case .none: return "없음"
        }
    }

    func stepped(_ direction: Int) -> TrackpadPlacement {
        let all = Self.allCases
        return all[(all.firstIndex(of: self)! + direction + all.count) % all.count]
    }
}

enum HostOS: String, CaseIterable {
    case windows, mac

    var label: String { self == .windows ? "Windows·Android" : "Mac" }
}

/// Everything typed on PhoneKey's keys goes through here, sent as physical key presses: the
/// receiver's own IME composes Hangul from them. Mirrors KeyboardSession.kt and Settings.kt.
@MainActor
final class AppModel: ObservableObject {
    @Published var screen: AppScreen = .settings
    @Published private(set) var status: HOGPPeripheral.Status = .starting
    /// The receiver's input language as far as we know, for the key labels.
    @Published var receiverMode: InputMode = .korean
    @Published private(set) var activeModifiers = 0
    @Published private(set) var capsOn = false
    @Published private(set) var sentLog = ""
    @Published var notice: String?

    // Settings. Nothing typed is ever stored.
    @Published var skin: Skin { didSet { save(skin.id, "skin"); feedback.mechanical = skin == .mechanical } }
    @Published var hostOS: HostOS { didSet { save(hostOS.rawValue, "hostOS") } }
    @Published var landscapeLayout: LandscapeLayout { didSet { save(landscapeLayout.rawValue, "landscape") } }
    @Published var trackpadPlacement: TrackpadPlacement { didSet { save(trackpadPlacement.rawValue, "trackpadPlacement") } }
    @Published var numberRow: Bool { didSet { save(numberRow, "numberRow") } }
    @Published var haptics: Bool { didSet { save(haptics, "haptics"); feedback.haptics = haptics } }
    @Published var keySound: Bool { didSet { save(keySound, "keySound"); feedback.sound = keySound } }
    @Published var sensitivity: Double { didSet { save(sensitivity, "sensitivity") } }
    @Published var gyroSensitivity: Double { didSet { save(gyroSensitivity, "gyroSensitivity") } }
    @Published var naturalScroll: Bool { didSet { save(naturalScroll, "naturalScroll"); mouse.naturalScroll = naturalScroll } }

    let feedback = KeyFeedback()
    private let peripheral = HOGPPeripheral()
    private var keys = KeyboardState()
    private var mouse = MouseAccumulator()
    private var mouseTimer: Timer?
    private let defaults = UserDefaults.standard

    init() {
        skin = Skin.byID(defaults.string(forKey: "skin"))
        hostOS = HostOS(rawValue: defaults.string(forKey: "hostOS") ?? "") ?? .windows
        landscapeLayout = LandscapeLayout(rawValue: defaults.string(forKey: "landscape") ?? "") ?? .splitFull
        trackpadPlacement = TrackpadPlacement(rawValue: defaults.string(forKey: "trackpadPlacement") ?? "") ?? .right
        numberRow = defaults.object(forKey: "numberRow") as? Bool ?? false
        haptics = defaults.object(forKey: "haptics") as? Bool ?? true
        keySound = defaults.object(forKey: "keySound") as? Bool ?? true
        sensitivity = defaults.object(forKey: "sensitivity") as? Double ?? 1
        gyroSensitivity = defaults.object(forKey: "gyroSensitivity") as? Double ?? 1
        naturalScroll = defaults.object(forKey: "naturalScroll") as? Bool ?? true
        feedback.haptics = haptics
        feedback.sound = keySound
        feedback.mechanical = skin == .mechanical
        mouse.naturalScroll = naturalScroll

        peripheral.onStatus = { [weak self] status in
            self?.status = status
            if case .connected = status, self?.screen == .settings { self?.screen = .keyboard }
        }
        peripheral.onLEDs = { [weak self] in self?.capsOn = $0 & 0x02 != 0 }
        peripheral.start()
        // At most one mouse report per display frame; movement accumulates in between.
        mouseTimer = Timer.scheduledTimer(withTimeInterval: 1.0 / 90, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.flushMouse() }
        }
    }

    var isConnected: Bool {
        if case .connected = status { return true }
        return false
    }

    var mac: Bool { hostOS == .mac }

    func restartBluetooth() {
        peripheral.stop()
        peripheral.start()
    }

    // MARK: Keys

    func keyDown(_ key: KeyDef) {
        switch key.kind {
        case .fnToggle, .page, .spacer:
            return
        case .hanEng:
            // Alone, so a waiting Shift or Ctrl isn't used up and doesn't change what 한/영 does.
            receiverMode = receiverMode.toggled
            send([.hanEng])
            return
        default:
            break
        }
        sendReports(keys.down(key))
        log(key.kind == .char ? key.label : "‹\(key.label.isEmpty ? "Space" : key.label)›")
        activeModifiers = keys.activeModifiers
    }

    func keyUp(_ key: KeyDef) {
        guard key.code != 0, key.kind != .hanEng else { return }
        sendReports(keys.up(key))
        activeModifiers = keys.activeModifiers
    }

    /// Lets go of every on-screen key, e.g. when the layout changes under the fingers.
    func releaseKeys() {
        sendReports(keys.releaseAll())
        activeModifiers = 0
    }

    func sendTest(_ text: String) {
        let tape = TapeBuilder.build(text, startMode: receiverMode)
        send(tape.strokes + (tape.endMode != receiverMode ? [.hanEng] : []))
    }

    // MARK: Mouse

    func mouseMove(dx: Double, dy: Double) { mouse.move(dx: dx, dy: dy) }
    func mouseScroll(dx: Double, dy: Double) { mouse.scroll(dx: dx, dy: dy) }
    func mousePress(_ button: Int) { mouse.press(button); flushMouse() }
    func mouseRelease(_ button: Int) { mouse.release(button); flushMouse() }
    func mouseClick(_ button: Int) { mouse.click(button); flushMouse() }

    private func flushMouse() {
        while let report = mouse.nextReport() { peripheral.sendMouse(report) }
    }

    // MARK: Sending

    private func send(_ strokes: [KeyStroke]) {
        guard !strokes.isEmpty else { return }
        // On a Mac, 한/영 is its input-source shortcut, Ctrl+Space.
        let reports = strokes.flatMap { stroke -> [[UInt8]] in
            if stroke == .hanEng && mac {
                return [KeyboardReport.of(UsKeyboard.modLeftCtrl), KeyboardReport.of(UsKeyboard.modLeftCtrl, [UsKeyboard.space]), KeyboardReport.release]
            }
            return KeyboardReport.reports(for: [stroke])
        }
        sendReports(reports)
        log(strokes.label)
    }

    private func sendReports(_ reports: [[UInt8]]) {
        guard !reports.isEmpty else { return }
        notice = isConnected ? nil : "수신기에 연결되어 있지 않아 전달되지 않았습니다"
        reports.forEach { peripheral.sendKeyboard($0) }
    }

    private func log(_ s: String) {
        sentLog = String((sentLog + s).suffix(80))
    }

    private func save(_ value: Any, _ key: String) {
        defaults.set(value, forKey: key)
    }
}

extension HOGPPeripheral.Status {
    var text: String {
        switch self {
        case .starting: return "블루투스 준비 중…"
        case .poweredOff: return "블루투스를 켜 주세요"
        case .unauthorized: return "설정에서 블루투스 권한을 허용해 주세요"
        case .unsupported: return "이 기기는 블루투스 LE를 지원하지 않습니다"
        case .advertising: return "연결 대기 중"
        case .connected(let n): return n > 1 ? "\(n)대에 연결됨" : "연결됨"
        case .failed(let reason): return reason
        }
    }
}
