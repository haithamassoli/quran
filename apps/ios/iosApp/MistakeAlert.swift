import AudioToolbox
import AVFoundation
import UIKit

/// What a take says of a mistake over the open microphone. The tones are far from a voice, so it does not take them for
/// one. Made here rather than bundled: they must be as short as this.
@MainActor
final class MistakeAlert {
    private var player: AVAudioPlayer?

    /// «وضع المعلّم» stops: two short tones, and a long vibration that also reaches a phone in a pocket.
    func stop(vibrate: Bool) {
        if vibrate { buzz() }
        if player == nil { player = try? AVAudioPlayer(data: Self.tones, fileTypeHint: AVFileType.wav.rawValue) }
        player?.currentTime = 0
        player?.play()
    }

    /// A mistake the take goes on after: the system's light pattern for an error. It has none behind the lock screen,
    /// where only the long vibration is left.
    func nudge() {
        guard UIApplication.shared.applicationState == .active else { return buzz() }
        allowHaptics()
        UINotificationFeedbackGenerator().notificationOccurred(.error)
    }

    private func buzz() {
        allowHaptics()
        AudioServicesPlaySystemSound(kSystemSoundID_Vibrate)
    }

    /// iOS silences vibrations while an app records, unless it says that it wants them.
    private func allowHaptics() {
        try? AVAudioSession.sharedInstance().setAllowHapticsAndSystemSoundsDuringRecording(true)
    }

    /// 16-bit mono WAV: 880 Hz, a gap, then 660 Hz, each fading out so neither end clicks.
    private static let tones: Data = {
        let rate = 22_050.0
        var samples: [Int16] = []
        for (frequency, seconds) in [(880.0, 0.12), (0, 0.05), (660.0, 0.2)] {
            let count = Int(rate * seconds)
            for index in 0..<count {
                let fade = min(1, Double(index) / 100) * (1 - Double(index) / Double(count))
                samples.append(Int16(sin(2 * .pi * frequency * Double(index) / rate) * fade * 16_000))
            }
        }
        let size = UInt32(samples.count * 2)
        var data = Data("RIFF".utf8)
        func append<T: FixedWidthInteger>(_ value: T) {
            withUnsafeBytes(of: value.littleEndian) { data.append(contentsOf: $0) }
        }
        append(36 + size)
        data.append(Data("WAVEfmt ".utf8))
        append(UInt32(16))
        append(UInt16(1))
        append(UInt16(1))
        append(UInt32(rate))
        append(UInt32(rate) * 2)
        append(UInt16(2))
        append(UInt16(16))
        data.append(Data("data".utf8))
        append(size)
        samples.forEach(append)
        return data
    }()
}
