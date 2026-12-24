import AVFoundation
import Shared
import Tilawa
import UIKit

/// Compose calls the host on the main thread. Tilawa runs inference on its engine thread. Keep the engine warm between
/// takes, but release it on leaving practice.
@MainActor
final class TilawaReciter: @preconcurrency RecitationHost {
    private var engine: Tilawa?
    private var microphone: TakeMicrophone?
    private var work: Task<Void, Never>?
    private var drain: Task<Void, Error>?
    private var loading: RecitationEvents?
    private var recording: RecitationEvents?
    private var files: [File: Double] = [:]
    private let alert = MistakeAlert()

    init() {
        // Before any take, so there is none to lose.
        VoiceFile.deleteLeft()
    }

    func start(passage: RecitationPassage?, classes: [String], record: Bool, events: RecitationEvents) {
        cancel()
        let range = passage.map {
            Passage(surah: Int($0.surah), fromAyah: Int($0.fromAyah), toAyah: Int($0.toAyah))
        }
        // Never let a previous take's audio teardown deactivate a new microphone.
        work = Task { [work] in
            await work?.value
            guard !Task.isCancelled else { return }
            let granted = await AVCaptureDevice.requestAccess(for: .audio)
            guard !Task.isCancelled else { return }
            guard granted else { return events.denied() }
            do {
                let tilawa = try await load(events)
                try Task.checkCancellation()
                let voice = record ? VoiceFile() : nil
                do {
                    try await listen(tilawa, range, classes: classes.map(ErrorClass.init), voice: voice, events)
                } catch {
                    voice?.discard()
                    throw error
                }
                // Nothing suspends between the check and the two events: the review takes the file, or it goes here.
                let path = await voice?.finish()
                guard !Task.isCancelled else {
                    voice?.discard()
                    return
                }
                if let path { events.recorded(path: path) }
                events.ended()
            } catch {
                guard !Task.isCancelled else { return }
                if error is TakeMicrophone.Unavailable {
                    events.microphoneFailed()
                } else if engine == nil {
                    events.loadFailed()
                } else {
                    events.engineFailed()
                }
            }
        }
    }

    func stop() {
        guard let microphone else { return }
        self.microphone = nil
        // stop() flushes the recognizer. The stream below delivers final decisions before ended().
        drain = Task { try await microphone.stop() }
    }

    func alert(vibrate: Bool) { alert.stop(vibrate: vibrate) }

    func nudge() { alert.nudge() }

    func cancel() {
        loading = nil
        work?.cancel()
    }

    func dispose() {
        cancel()
        work = Task { [work] in
            await work?.value
            await engine?.dispose()
            engine = nil
        }
    }

    private func load(_ events: RecitationEvents) async throws -> Tilawa {
        if let engine { return engine }
        files = [:]
        loading = events
        defer { loading = nil }
        let options = TilawaOptions(tier: .lite, telemetry: false) { [weak self] progress in
            Task { @MainActor in self?.report(progress) }
        }
        Self.deleteOldModels(in: options.cacheDirectory)
        let tilawa = try await Tilawa.create(options)
        engine = tilawa
        return tilawa
    }

    /// Deletes what Tilawa 2 downloaded, about 36 MB that nothing reads any more, before the new models need the space.
    /// The system clears the caches folder only when it runs short. Best effort: the next load tries again.
    private static func deleteOldModels(in directory: URL) {
        let old = ["tilawa-v3-lite-c16-l256-int8@1", "tilawa-v5-word-microscope-int8@1", "reference/ref-v3.json"]
        for name in old {
            try? FileManager.default.removeItem(at: directory.appendingPathComponent(name))
        }
    }

    /// The three downloads, weighted by size: the v6 lite tracker (25.7 MB), its verifier (13.7 MB) and the reference
    /// (2.3 MB). The SDK reports both models as the "model" stage, so only their sizes tell them apart.
    /// Cached files report themselves complete, so a reader who already has the tracker sees just the verifier fill
    /// the last third.
    private enum File {
        case tracker, verifier, reference

        init(_ progress: LoadProgress) {
            if progress.stage != "model" {
                self = .reference
            } else {
                self = progress.total < Self.verifierLimit ? .verifier : .tracker
            }
        }

        var share: Double {
            switch self {
            case .tracker: 0.62
            case .verifier: 0.33
            case .reference: 0.05
            }
        }

        // Between the verifier's 13.7 MB and the tracker's 25.7 MB.
        private static let verifierLimit: Int64 = 20_000_000
    }

    private func report(_ progress: LoadProgress) {
        guard let loading else { return }
        let previous = percent
        let file = File(progress)
        files[file] = max(files[file] ?? 0, progress.fraction)
        if percent != previous { loading.loading(fraction: Float(percent) / 100) }
    }

    // Rounded: the shares add up to 1 only approximately in floating point.
    private var percent: Int { Int((files.reduce(0) { $0 + $1.key.share * $1.value } * 100).rounded()) }

    private func listen(
        _ engine: Tilawa,
        _ passage: Passage?,
        classes: [ErrorClass],
        voice: VoiceFile?,
        _ events: RecitationEvents
    ) async throws {
        let policy = SessionPolicy(confirm: .nextWord, pronunciation: classes.isEmpty ? nil : .only(classes))
        let session: TilawaSession
        if let passage {
            session = try await engine.startMemorization(passage, policy: policy)
        } else {
            session = try await engine.startFreeRecitation(policy: policy)
        }
        defer { session.dispose() }
        let stream = session.events
        try Task.checkCancellation()
        guard UIApplication.shared.applicationState != .background else { throw CancellationError() }
        let mic = try TakeMicrophone(session, voice: voice) { [weak self] in
            // What was heard until then is still worth a review.
            Task { @MainActor in self?.recording?.interrupted() }
        }
        microphone = mic
        recording = events
        let interruptions = watchInterruptions()
        defer {
            NotificationCenter.default.removeObserver(interruptions)
            recording = nil
            microphone = nil
            drain = nil
        }
        do {
            try Task.checkCancellation()
            events.listening()
            for try await event in stream {
                try Task.checkCancellation()
                forward(event, free: passage == nil, to: events)
            }
            // Completion of the event stream alone does not guarantee that the final audio succeeded.
            try await drain?.value
            try Task.checkCancellation()
        } catch {
            // Cancelling iteration leaves the microphone open until we stop it.
            try? await mic.stop()
            throw error
        }
    }

    /// After a call or Siri the microphone records again only if the system says the app should. When it does not, the
    /// take would go on listening to nothing.
    private func watchInterruptions() -> any NSObjectProtocol {
        NotificationCenter.default.addObserver(
            forName: AVAudioSession.interruptionNotification, object: nil, queue: .main
        ) { [weak self] note in
            let type = note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt
            let options = note.userInfo?[AVAudioSessionInterruptionOptionKey] as? UInt ?? 0
            guard type == AVAudioSession.InterruptionType.ended.rawValue,
                  !AVAudioSession.InterruptionOptions(rawValue: options).contains(.shouldResume) else { return }
            MainActor.assumeIsolated { self?.recording?.interrupted() }
        }
    }

    private func forward(_ event: TilawaEvent, free: Bool, to events: RecitationEvents) {
        switch event {
        case .position(let position):
            events.position(
                state: position.state.rawValue,
                held: position.hold == "start" || (free && position.spanHold == true),
                observed: position.observed.map { $0.word.recitationLocation },
                hypotheses: position.hypotheses?.map { $0.word.recitationLocation } ?? [],
                start: position.observed.first?.span.start.recitationLocation,
                withdrawn: position.withdrawn.map(\.recitationLocation)
            )
        case .checker(let check):
            events.check(
                id: check.id,
                location: check.location.recitationLocation,
                errorClass: check.errorClass.rawValue,
                state: check.state.rawValue,
                due: check.due == true,
                expected: check.expected,
                observed: check.observed,
                json: check.json
            )
        default:
            break
        }
    }
}

private extension PositionEvent {
    /// The words the tracker takes back. The SDK's type does not have them yet, only the event's JSON.
    var withdrawn: [WordRef] {
        struct Words: Decodable { var withdrawn: [WordRef]? }
        guard json.contains("\"withdrawn\"") else { return [] }
        return (try? JSONDecoder().decode(Words.self, from: Data(json.utf8)))?.withdrawn ?? []
    }
}

private extension WordRef {
    var recitationLocation: RecitationLocation {
        RecitationLocation(surah: Int32(surah), ayah: Int32(ayah), word: Int32(word))
    }
}
