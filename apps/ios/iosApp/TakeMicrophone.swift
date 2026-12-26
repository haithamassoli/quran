import AVFoundation
import Tilawa

/// The microphone of a take. The SDK has one, `listen`, but gives none of its audio back, and the review plays the
/// reader's own voice. This one captures as that does (the same audio session, and a restart after an interruption or a
/// change of route), converts the audio once to the 16 kHz mono the models take, and hands it to the session and to the
/// recording.
///
/// Every change to the audio engine runs on `queue`, so a restart from a notification can't race `stop()`.
final class TakeMicrophone: @unchecked Sendable {
    struct Unavailable: Error {}

    private let session: TilawaSession
    private let voice: VoiceFile?
    private let engine = AVAudioEngine()
    private let queue = DispatchQueue(label: "aywabayan.microphone")
    // On `queue` once started.
    private var observers: [any NSObjectProtocol] = []
    private var closed = false
    private var interrupted = false
    /// Counts the restarts asked for, so that a second try gives way to a later restart.
    private var restarts = 0
    private var lost: (@Sendable () -> Void)?

    /// - Parameters:
    ///   - voice: where to keep the voice; `nil` keeps none of it.
    ///   - lost: the microphone stopped and does not start again; called at most once.
    init(_ session: TilawaSession, voice: VoiceFile?, lost: @escaping @Sendable () -> Void) throws {
        self.session = session
        self.voice = voice
        self.lost = lost
        do {
            let audio = AVAudioSession.sharedInstance()
            // `measurement` turns off the voice processing (gain control, noise suppression) the models weren't
            // trained with.
            try audio.setCategory(.playAndRecord, mode: .measurement, options: [.defaultToSpeaker])
            try audio.setActive(true)
            observe(AVAudioSession.interruptionNotification, of: audio) { [weak self] note in
                let type = note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt
                let began = type == AVAudioSession.InterruptionType.began.rawValue
                let ended = type == AVAudioSession.InterruptionType.ended.rawValue
                let options = note.userInfo?[AVAudioSessionInterruptionOptionKey] as? UInt ?? 0
                let resumes = AVAudioSession.InterruptionOptions(rawValue: options).contains(.shouldResume)
                self?.queue.async { [weak self] in
                    self?.interrupted = began
                    // After a call or Siri the microphone records again only if the system says the app should. When it
                    // does not, the take would go on listening to nothing.
                    if ended, !resumes { self?.giveUp() }
                }
                return ended && resumes
            }
            observe(.AVAudioEngineConfigurationChange, of: engine) { _ in true }
            try queue.sync { try run() }
        } catch {
            close()
            throw Unavailable()
        }
    }

    /// Stops the microphone and ends the session, whose last decisions arrive on its events.
    func stop() async throws {
        close()
        _ = try await session.end()
    }

    private func observe(
        _ name: Notification.Name,
        of object: AnyObject,
        restartsOn condition: @escaping @Sendable (Notification) -> Bool
    ) {
        observers.append(
            NotificationCenter.default.addObserver(forName: name, object: object, queue: nil) { [weak self] in
                if condition($0) { self?.restart() }
            }
        )
    }

    private func run() throws {
        let input = engine.inputNode
        let format = input.outputFormat(forBus: 0)
        guard format.sampleRate > 0, format.channelCount > 0, let speech = Speech(from: format) else {
            throw Unavailable()
        }
        input.installTap(onBus: 0, bufferSize: 4096, format: format) { [session, voice] buffer, _ in
            guard let samples = speech.convert(buffer) else { return }
            session.pushAudio(samples.floats, sampleRate: Speech.sampleRate)
            voice?.add(samples)
        }
        engine.prepare()
        try engine.start()
    }

    /// An interruption or a new route stops the engine and can change the input's format. A new input may need a
    /// moment; if it still does not start then, nobody listens any more, and the take has to say so. During a call the
    /// microphone cannot start: that take goes on, or ends, when the call does.
    private func restart() {
        queue.async { [weak self] in
            guard let self else { return }
            restarts += 1
            attempt(restarts, again: true)
        }
    }

    /// On `queue`.
    private func attempt(_ number: Int, again: Bool) {
        // A later restart may be running well: this one must not stop it.
        guard !closed, number == restarts else { return }
        engine.stop()
        engine.inputNode.removeTap(onBus: 0)
        do {
            try run()
        } catch {
            guard !interrupted else { return }
            if again {
                queue.asyncAfter(deadline: .now() + 0.5) { [weak self] in self?.attempt(number, again: false) }
            } else {
                giveUp()
            }
        }
    }

    /// On `queue`.
    private func giveUp() {
        lost?()
        lost = nil
    }

    private func close() {
        queue.sync {
            guard !closed else { return }
            closed = true
            observers.forEach(NotificationCenter.default.removeObserver)
            observers = []
            engine.inputNode.removeTap(onBus: 0)
            engine.stop()
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }
    }
}

/// One stream of the microphone's audio, resampled to what Tilawa takes. Its calls must not overlap: one tap.
private final class Speech {
    static let sampleRate = 16_000.0

    private let converter: AVAudioConverter
    private let format: AVAudioFormat

    init?(from input: AVAudioFormat) {
        guard
            let format = AVAudioFormat(standardFormatWithSampleRate: Self.sampleRate, channels: 1),
            let converter = AVAudioConverter(from: input, to: format)
        else { return nil }
        converter.downmix = true
        self.converter = converter
        self.format = format
    }

    /// `noDataNow` keeps the converter's state between buffers, so that they join without a click.
    func convert(_ buffer: AVAudioPCMBuffer) -> AVAudioPCMBuffer? {
        let ratio = Self.sampleRate / buffer.format.sampleRate
        let capacity = AVAudioFrameCount(Double(buffer.frameLength) * ratio) + 32
        guard let output = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: capacity) else { return nil }
        var given = false
        converter.convert(to: output, error: nil) { _, status in
            status.pointee = given ? .noDataNow : .haveData
            defer { given = true }
            return given ? nil : buffer
        }
        return output.frameLength > 0 ? output : nil
    }
}

private extension AVAudioPCMBuffer {
    var floats: [Float] {
        guard let samples = floatChannelData?[0] else { return [] }
        return Array(UnsafeBufferPointer(start: samples, count: Int(frameLength)))
    }
}

/// Writes the voice of a take to an AAC file as it is spoken: an hour takes about 20 MB, and none of it stays in
/// memory.
///
/// The recording must never cost the reader the take: the microphone never waits for it, and whatever goes wrong (a
/// full disk) leaves a review without a player.
final class VoiceFile: @unchecked Sendable {
    /// The cache is in no backup, and the system may empty it when the phone is full.
    private static let folder = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0]
        .appendingPathComponent("recitation", isDirectory: true)

    /// Some of the voice on its way to `queue`. `Speech` makes a buffer for each piece, and nobody changes it after.
    private struct Piece: @unchecked Sendable {
        let samples: AVAudioPCMBuffer
    }

    private let url = folder.appendingPathComponent("take-\(UUID().uuidString).m4a")
    private let queue = DispatchQueue(label: "aywabayan.voice")
    // On `queue`.
    private var file: AVAudioFile?
    private var failed = false

    /// Deletes recordings whose review never closed, since the app was closed or stopped under it. Called as it starts.
    static func deleteLeft() {
        try? FileManager.default.removeItem(at: folder)
    }

    func add(_ samples: AVAudioPCMBuffer) {
        let piece = Piece(samples: samples)
        queue.async { [self] in
            guard !failed else { return }
            do {
                let file = try file ?? open()
                self.file = file
                try file.write(from: piece.samples)
            } catch {
                // One lost piece spoils it: a recording with a hole would accuse the reader of a word they did say.
                failed = true
                file = nil
            }
        }
    }

    /// Closes the file; `nil` when it does not hold the whole voice, or nothing was said.
    func finish() async -> String? {
        await withCheckedContinuation { done in
            queue.async { [self] in
                // The file is complete only once the writer is gone.
                file = nil
                let playable = !failed && (try? AVAudioFile(forReading: url))?.length ?? 0 > 0
                if !playable { try? FileManager.default.removeItem(at: url) }
                done.resume(returning: playable ? url.path : nil)
            }
        }
    }

    /// For a take that ended without a review to give the recording to.
    func discard() {
        queue.async { [self] in
            failed = true
            file = nil
            try? FileManager.default.removeItem(at: url)
        }
    }

    private func open() throws -> AVAudioFile {
        try FileManager.default.createDirectory(at: Self.folder, withIntermediateDirectories: true)
        return try AVAudioFile(
            forWriting: url,
            settings: [
                AVFormatIDKey: kAudioFormatMPEG4AAC,
                AVSampleRateKey: Speech.sampleRate,
                AVNumberOfChannelsKey: 1,
                AVEncoderBitRateKey: 48_000
            ],
            commonFormat: .pcmFormatFloat32,
            interleaved: false
        )
    }
}
