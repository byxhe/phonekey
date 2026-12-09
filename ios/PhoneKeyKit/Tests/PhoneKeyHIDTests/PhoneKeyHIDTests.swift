import Foundation
import Testing
@testable import PhoneKeyHID

/// Same checks as the Kotlin tests in android/core.
struct PhoneKeyHIDTests {
    @Test func descriptorMatchesSharedSpec() throws {
        let url = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("spec/hid-report-descriptor.hex")
        let spec = try String(contentsOf: url, encoding: .utf8)
            .split(separator: "\n")
            .flatMap { $0.split(separator: "#", maxSplits: 1, omittingEmptySubsequences: false).first!.split(separator: " ") }
            .map { UInt8($0, radix: 16)! }
        #expect(spec == ReportDescriptor.bytes)
    }

    private func widths(_ l: KeyLayout) -> [Double] { l.rows.map { $0.reduce(0) { $0 + $1.width } } }

    @Test func layoutsAreEven() {
        #expect(widths(KeyLayouts.full) == Array(repeating: 15, count: 6))
        #expect(widths(KeyLayouts.special) == [10, 10])
        #expect(widths(KeyLayouts.specialFn) == [10, 10])
        #expect(widths(KeyLayouts.phoneLetters) == Array(repeating: 11, count: 5))
        #expect(widths(KeyLayouts.phoneSymbols) == Array(repeating: 11, count: 5))
        for l in [KeyLayouts.gboardLetters, KeyLayouts.gboardSymbols, KeyLayouts.gboardSymbols2] {
            #expect(widths(l) == Array(repeating: 10, count: 4))
        }
        #expect(widths(KeyLayouts.splitLeft).max() == 7.25)
        #expect(KeyLayouts.full.rows.flatMap { $0 }.first { $0.label == "R" }?.shiftJamo == "ㄲ")
        let fnOff = KeyLayouts.special.rows[0].firstIndex { $0.kind == .fnToggle }
        let fnOn = KeyLayouts.specialFn.rows[0].firstIndex { $0.kind == .fnToggle }
        #expect(fnOff == fnOn)
    }

    @Test func portraitSymbolsCoverAscii() {
        let typed = Set((KeyLayouts.gboardSymbols.rows + KeyLayouts.gboardSymbols2.rows + KeyLayouts.gboardLetters.rows)
            .flatMap { $0 }.filter { $0.kind == .char }.map(\.label))
        for c in "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~0123456789" { #expect(typed.contains(String(c)), "missing \(c)") }
    }

    @Test func functionLayoutKeysDontOverlap() {
        let keys = KeyLayouts.function.placed
        #expect(KeyLayouts.function.heightUnits == 5)
        for (i, a) in keys.enumerated() {
            for b in keys[(i + 1)...] {
                let overlap = a.x < b.x + b.width - 0.001 && b.x < a.x + a.width - 0.001 && a.y < b.y + b.height - 0.001 && b.y < a.y + a.height - 0.001
                #expect(!overlap, "\(a.key.label) overlaps \(b.key.label)")
            }
        }
    }

    @Test func splitAndMac() {
        let (left, right) = KeyLayouts.phoneLetters.split()
        #expect(left.rows.flatMap { $0 }.contains { $0.label == "T" })
        #expect(right.rows.flatMap { $0 }.contains { $0.label == "Y" })
        #expect(left.rows.last!.contains { $0.code == UsKeyboard.space } && right.rows.last!.contains { $0.code == UsKeyboard.space })
        let row = KeyLayouts.full.forMac().rows.last!
        #expect(row.prefix(3).map(\.label) == ["⌃", "⌥", "⌘"])
        #expect(row[1].code == UsKeyboard.leftAlt && row[2].code == UsKeyboard.leftGUI)
        let at = KeyLayouts.phoneSymbols.rows.flatMap { $0 }.first { $0.label == "@" }!
        var s = KeyboardState()
        #expect(text(s.down(at)) == ["2:31"])
    }

    @Test func cursorSlideAndSwipe() {
        var slide = CursorSlide(startSlop: 10, stepX: 10, stepY: 30, x: 100, y: 100)
        #expect(slide.move(x: 105, y: 103).isEmpty)
        #expect(slide.move(x: 112, y: 100) == [UsKeyboard.right])
        #expect(slide.move(x: 91, y: 100) == [UsKeyboard.left]) // 110 → 91: one whole step
        var g = TrackpadGestures(touchSlop: 10)
        _ = g.down(0, x: 100, y: 100, time: 0)
        _ = g.down(1, x: 150, y: 100, time: 0.01)
        _ = g.down(2, x: 200, y: 100, time: 0.02)
        var swipes: [PointerAction] = []
        for i in 1...10 { for id in 0...2 { swipes += g.move(id, x: 100 + Double(id) * 50 + Double(i) * 12, y: 100) } }
        #expect(swipes.filter { if case .swipe = $0 { return true } else { return false } } == [.swipe(1)])
        _ = g.up(0, time: 0.3); _ = g.up(1, time: 0.3)
        #expect(g.up(2, time: 0.3).isEmpty)
    }

    @Test func airMouseAndSounds() {
        var m = GyroMouse()
        for i in 0..<100 { let r = m.update(rateX: i % 2 == 0 ? 0.01 : -0.01, rateZ: 0.015, dt: 0.01); #expect(r.dx == 0 && r.dy == 0) }
        var left = GyroMouse()
        #expect(left.update(rateX: 0, rateZ: 1, dt: 0.02).dx < 0)
        var up = GyroMouse()
        #expect(up.update(rateX: 1, rateZ: 0, dt: 0.02).dy < 0)
        for pcm in [ClickSynth.soft(), ClickSynth.mechanical()] {
            #expect(pcm.count < ClickSynth.rate / 5 && pcm.map { abs(Int($0)) }.max()! > 3000)
        }
        #expect(ClickSynth.wav([Int16](repeating: 0, count: 10)).count == 64)
    }

    private func text(_ reports: [[UInt8]]) -> [String] {
        reports.map { r in "\(r[0]):" + r[2...].filter { $0 != 0 }.map(String.init).joined(separator: ",") }
    }

    @Test func modifiers() {
        let ctrl = KeyDef("Ctrl", UsKeyboard.leftCtrl, kind: .modifier)
        let win = KeyDef("Win", UsKeyboard.leftGUI, kind: .modifier)
        let c = KeyDef("C", 6, kind: .char)
        var s = KeyboardState()
        // Held with another finger.
        _ = s.down(ctrl)
        #expect(text(s.down(c)) == ["1:6"])
        #expect(text(s.up(c)) == ["1:"])
        #expect(text(s.up(ctrl)) == ["0:"])
        // Tapped: applies to the next key only.
        _ = s.down(ctrl)
        #expect(s.up(ctrl).isEmpty)
        #expect(text(s.down(c)) == ["1:6"])
        #expect(text(s.up(c)) == ["0:"])
        // Tapped twice: sent alone.
        _ = s.down(win); _ = s.up(win); _ = s.down(win)
        #expect(text(s.up(win)) == ["8:", "0:"])
    }

    @Test func gestures() {
        var g = TrackpadGestures(touchSlop: 10)
        _ = g.down(0, x: 100, y: 100, time: 0)
        #expect(g.up(0, time: 0.1) == [.click(MouseReport.left)])

        _ = g.down(0, x: 100, y: 100, time: 1)
        _ = g.down(1, x: 200, y: 100, time: 1.01)
        _ = g.up(1, time: 1.08)
        #expect(g.up(0, time: 1.09) == [.click(MouseReport.right)])

        _ = g.down(0, x: 100, y: 100, time: 2)
        #expect(g.tick(time: 2.5) == [.press(MouseReport.left)])
        #expect(g.move(0, x: 150, y: 100) == [.move(dx: 50, dy: 0)])
        #expect(g.up(0, time: 3) == [.release(MouseReport.left)])
    }

    @Test func mouseReports() {
        #expect(MouseReport.of(buttons: 1, dx: -2, dy: 300, wheel: 200, pan: -1) == [1, 0xFE, 0x7F, 0x7F, 0xFF])
        var m = MouseAccumulator()
        m.move(dx: 0.6, dy: 0)
        #expect(m.nextReport() == nil)
        m.move(dx: 0.6, dy: 0)
        #expect(m.nextReport() == [0, 1, 0, 0, 0])
        m.move(dx: 300, dy: 0)
        #expect(m.nextReport() == [0, 127, 0, 0, 0])
        #expect(m.nextReport() == [0, 127, 0, 0, 0])
        #expect(m.nextReport() == [0, 46, 0, 0, 0])
        m.click(MouseReport.left)
        #expect(m.nextReport()?.first == 1)
        #expect(m.nextReport()?.first == 0)
        #expect(m.nextReport() == nil)
    }

    @Test func keyReportsPressShiftFirst() {
        #expect(KeyboardReport.reports(for: [.key("R")]) == [
            [2, 0, 0, 0, 0, 0, 0, 0], [2, 0, 0x15, 0, 0, 0, 0, 0], [0, 0, 0, 0, 0, 0, 0, 0],
        ])
    }
}
