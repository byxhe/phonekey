import AVFoundation
import PhoneKeyHID
import UIKit

/// Key clicks and haptics. Sounds use the ambient audio session, so the ring/silent switch mutes them;
/// the mechanical skin gets a mechanical switch sound. Mirrors KeyFeedback.kt.
final class KeyFeedback {
    var haptics = true
    var sound = true
    var mechanical = false

    private let light = UIImpactFeedbackGenerator(style: .light)
    private let medium = UIImpactFeedbackGenerator(style: .medium)
    private let heavy = UIImpactFeedbackGenerator(style: .heavy)
    private let selection = UISelectionFeedbackGenerator()
    private let soft: [AVAudioPlayer]
    private let switchSound: [AVAudioPlayer]
    private var next = 0

    init() {
        try? AVAudioSession.sharedInstance().setCategory(.ambient, options: [.mixWithOthers])
        func players(_ pcm: [Int16]) -> [AVAudioPlayer] {
            let data = ClickSynth.wav(pcm)
            return (0..<4).compactMap { _ in
                let p = try? AVAudioPlayer(data: data)
                p?.volume = 0.6
                p?.prepareToPlay()
                return p
            }
        }
        soft = players(ClickSynth.soft())
        switchSound = players(ClickSynth.mechanical())
    }

    /// A key went down.
    func key() {
        if haptics { light.impactOccurred() }
        click()
    }

    /// A mouse button: sounds like a key, feels firmer.
    func button() {
        if haptics { medium.impactOccurred() }
        click()
    }

    /// A small step, e.g. each cursor move while sliding on the space bar.
    func tick() {
        if haptics { selection.selectionChanged() }
    }

    func longPress() {
        if haptics { heavy.impactOccurred() }
    }

    private func click() {
        guard sound else { return }
        let pool = mechanical ? switchSound : soft
        guard !pool.isEmpty else { return }
        let player = pool[next % pool.count]
        next += 1
        player.currentTime = 0
        player.play()
    }
}
