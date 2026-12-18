import AVFoundation
import Shared
import Tilawa
import UIKit

/// Compose calls the host on the main thread. Tilawa runs inference on its engine thread and resamples
/// the microphone natively. Keep the engine warm between takes, but release it on leaving practice.
@MainActor
final class TilawaReciter: @preconcurrency RecitationHost {
    private var engine: Tilawa?
    private var microphone: Microphone?
    private var work: Task<Void, Never>?
    private var drain: Task<Void, Error>?
    private var loading: RecitationEvents?
    private var model: Double = 0
    private var reference: Double = 0

    func start(passage: RecitationPassage?, pronunciation: Bool, events: RecitationEvents) {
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
                try await listen(tilawa, range, pronunciation: pronunciation, events)
                if !Task.isCancelled { events.ended() }
            } catch {
                guard !Task.isCancelled else { return }
                if let failure = error as? TilawaError, failure.name == "MicrophoneError" {
                    if failure.reason == "denied" { events.denied() } else { events.microphoneFailed() }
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
        drain = Task { _ = try await microphone.stop() }
    }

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
        model = 0
        reference = 0
        loading = events
        defer { loading = nil }
        let tilawa = try await Tilawa.create(TilawaOptions(tier: .lite, telemetry: false) { [weak self] progress in
            Task { @MainActor in self?.report(progress) }
        })
        engine = tilawa
        return tilawa
    }

    // The model and reference load independently. Weight their progress by the size of each download. The SDK reports
    // the small v5 word verifier as a model too, after the tracker: keeping the maximum stops the bar running back.
    private func report(_ progress: LoadProgress) {
        guard let loading else { return }
        let previous = percent
        if progress.stage == "model" {
            model = max(model, progress.fraction)
        } else {
            reference = max(reference, progress.fraction)
        }
        if percent != previous { loading.loading(fraction: Float(percent) / 100) }
    }

    private var percent: Int { Int(model * 75 + reference * 25) }

    private func listen(
        _ engine: Tilawa,
        _ passage: Passage?,
        pronunciation: Bool,
        _ events: RecitationEvents
    ) async throws {
        let policy = SessionPolicy(confirm: .nextWord, pronunciation: pronunciation ? .all : nil)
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
        let mic = try await engine.listen(session)
        microphone = mic
        defer {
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
            // Cancelling iteration leaves the SDK microphone open until we stop it.
            _ = try? await mic.stop()
            throw error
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
                start: position.observed.first?.span.start.recitationLocation
            )
        case .checker(let check):
            events.check(
                id: check.id,
                location: check.location.recitationLocation,
                errorClass: check.errorClass.rawValue,
                state: check.state.rawValue,
                due: check.due == true
            )
        default:
            break
        }
    }
}

private extension WordRef {
    var recitationLocation: RecitationLocation {
        RecitationLocation(surah: Int32(surah), ayah: Int32(ayah), word: Int32(word))
    }
}
