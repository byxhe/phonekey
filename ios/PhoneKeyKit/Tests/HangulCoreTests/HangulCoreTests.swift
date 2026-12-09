import Foundation
import Testing
@testable import HangulCore

/// Same vectors and scenarios as the Kotlin tests in android/core.
struct HangulCoreTests {
    struct Vector {
        let mode: InputMode
        let text: String
        let keys: String
    }

    static let vectors: [Vector] = {
        let url = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("spec/hangul-vectors.txt")
        let contents = try! String(contentsOf: url, encoding: .utf8)
        return contents.split(separator: "\n", omittingEmptySubsequences: true)
            .filter { !$0.hasPrefix("#") }
            .map { line in
                let parts = line.components(separatedBy: " | ")
                return Vector(
                    mode: parts[0] == "K" ? .korean : .english,
                    text: parts[1].replacingOccurrences(of: "\\n", with: "\n"),
                    keys: parts[2]
                )
            }
    }()

    @Test func sharedVectors() {
        #expect(!Self.vectors.isEmpty)
        for v in Self.vectors {
            let tape = TapeBuilder.build(v.text, startMode: v.mode)
            #expect(tape.strokes.label == v.keys, "keys for \(v.text)")
            #expect(ReceiverSimulator(mode: v.mode).after(tape.strokes).text == tape.text)
        }
    }

    @Test func everySyllableRoundTrips() {
        for code in UInt32(0xAC00)...0xD7A3 {
            let s = String(Character(Unicode.Scalar(code)!))
            let tape = TapeBuilder.build(s, startMode: .korean)
            #expect(ReceiverSimulator(mode: .korean).after(tape.strokes).text == s)
        }
    }

    private func sends(_ states: [String], mode: InputMode = .korean) -> [String] {
        var planner = SyncPlanner(mode: mode)
        return states.map { planner.update($0).label }
    }

    @Test func planner() {
        #expect(sends(["ㅎ", "하", "한"]) == ["g", "k", "s"])
        #expect(sends(["ㅎ", "하", "한", "하나"]) == ["g", "k", "s", "k"])
        #expect(sends(["ㅎ", "하", "한", "하", "ㅎ", ""]) == ["g", "k", "s", "⌫", "⌫", "⌫"])
        #expect(sends(["안녕 ", "안녕", "안"]) == ["dkssud␣", "⌫", "⌫"])
        #expect(sends(["안녕 ", "안녕", "안", "앉"]) == ["dkssud␣", "⌫", "⌫", "⌫dksw"])
        #expect(sends(["안녕 ", "안녕", "안", "안ㅈ"]) == ["dkssud␣", "⌫", "⌫", "⇄⇄w"])
        #expect(sends(["a", "a ", "a 가", "a ", "a 가"]) == ["⇄a", "␣", "⇄rk", "⌫⌫⇄", "⇄rk"])
        #expect(sends(["teh", "the"], mode: .english) == ["teh", "⌫⌫he"])
        #expect(sends(["ab", "a", "", "c"]) == ["⇄ab", "⌫", "⌫", "c"])
    }

    @Test func backspaceWhileComposing() {
        var sim = ReceiverSimulator(mode: .korean).after("rkqt".map { .key($0) })
        var shown = [sim.text]
        while !sim.text.isEmpty {
            sim.press(.backspace)
            shown.append(sim.text)
        }
        #expect(shown == ["값", "갑", "가", "ㄱ", ""])
    }
}
