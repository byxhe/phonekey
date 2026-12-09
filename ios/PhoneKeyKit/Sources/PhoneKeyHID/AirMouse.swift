import Foundation

/// An "air mouse": gyroscope rates to pointer movement for a phone held screen up, top forward.
/// Mirrors GyroMouse.kt: turning the hand (around the screen's normal, z) moves sideways; tilting the
/// top up or down (around x) moves up and down. Slow readings are treated as sensor bias.
public struct GyroMouse {
    public var sensitivity: Double
    private var biasX = 0.0
    private var biasZ = 0.0

    private static let deadZone = 0.03
    private static let biasLearning = 0.02
    private static let countsPerRadian = 900.0

    public init(sensitivity: Double = 1) { self.sensitivity = sensitivity }

    /// Pointer movement in mouse counts for rates in rad/s held for `dt` seconds.
    public mutating func update(rateX: Double, rateZ: Double, dt: Double) -> (dx: Double, dy: Double) {
        let x = rateX - biasX
        let z = rateZ - biasZ
        if abs(x) < Self.deadZone { biasX += x * Self.biasLearning }
        if abs(z) < Self.deadZone { biasZ += z * Self.biasLearning }
        let sideways = Self.dead(z)
        let vertical = Self.dead(x)
        let speed = (sideways * sideways + vertical * vertical).squareRoot()
        let gain = Self.countsPerRadian * sensitivity * (0.5 + min(speed, 3) * 0.8) * dt
        return (-sideways * gain + 0, -vertical * gain + 0)
    }

    private static func dead(_ v: Double) -> Double { abs(v) < deadZone ? 0 : v - (v > 0 ? deadZone : -deadZone) }
}

/// Key sounds made on the fly. Mirrors ClickSynth.kt: 16-bit mono PCM at `rate`.
public enum ClickSynth {
    public static let rate = 44100

    /// A short, soft tick like a phone keyboard's.
    public static func soft() -> [Int16] {
        render(0.02) { t, noise in
            (noise * 0.55 + sin(2 * .pi * 3400 * t) * 0.45) * exp(-t / 0.0022) * 0.45
        }
    }

    /// A mechanical switch: a sharp click, then the keycap bottoming out with a low "thock".
    public static func mechanical() -> [Int16] {
        render(0.09) { t, noise in
            let click = exp(-t / 0.0007) * noise * 0.9
            let b = t - 0.011
            let bottom = b < 0 ? 0 : exp(-b / 0.005) * noise * 0.45 + exp(-b / 0.018) * (sin(2 * .pi * 190 * b) * 0.5 + sin(2 * .pi * 540 * b) * 0.22)
            return (click + bottom) * 0.7
        }
    }

    private static func render(_ seconds: Double, _ sample: (Double, Double) -> Double) -> [Int16] {
        var generator = SplitMix(seed: 7)
        var last = 0.0
        return (0..<Int(seconds * Double(rate))).map { i in
            // Differenced white noise: brighter, like plastic hitting plastic.
            let white = generator.nextUnit()
            let noise = (white - last) / 2
            last = white
            return Int16(max(-1, min(1, sample(Double(i) / Double(rate), noise))) * Double(Int16.max))
        }
    }

    /// A WAV file holding `pcm`.
    public static func wav(_ pcm: [Int16]) -> Data {
        var data = Data()
        func append<T: FixedWidthInteger>(_ v: T) { withUnsafeBytes(of: v.littleEndian) { data.append(contentsOf: $0) } }
        let bytes = pcm.count * 2
        data.append(contentsOf: Array("RIFF".utf8)); append(UInt32(36 + bytes)); data.append(contentsOf: Array("WAVE".utf8))
        data.append(contentsOf: Array("fmt ".utf8)); append(UInt32(16)); append(UInt16(1)); append(UInt16(1))
        append(UInt32(rate)); append(UInt32(rate * 2)); append(UInt16(2)); append(UInt16(16))
        data.append(contentsOf: Array("data".utf8)); append(UInt32(bytes))
        pcm.forEach { append($0) }
        return data
    }

    /// A tiny deterministic generator so every build makes the same sound.
    private struct SplitMix {
        var state: UInt64
        init(seed: UInt64) { state = seed }
        mutating func nextUnit() -> Double {
            state &+= 0x9E3779B97F4A7C15
            var z = state
            z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
            z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
            z ^= z >> 31
            return Double(z >> 11) / Double(1 << 53) * 2 - 1
        }
    }
}
