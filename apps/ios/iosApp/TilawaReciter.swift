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

    func start(surah: Int32, fromAyah: Int32, toAyah: Int32, events: RecitationEvents) {
        cancel()
        let passage = Passage(surah: Int(surah), fromAyah: Int(fromAyah), toAyah: Int(toAyah))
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
                try await listen(tilawa, passage, events)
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

    // The model and reference load independently. Weight their progress by the size of each download.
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

    private func listen(_ engine: Tilawa, _ passage: Passage, _ events: RecitationEvents) async throws {
        let session = try await engine.startMemorization(passage, policy: SessionPolicy(confirm: .nextWord))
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
                forward(event, to: events)
            }
            // Completion of the event stream alone does not guarantee that the final audio succeeded.
            try await drain?.value
            try Task.checkCancellation()
        } catch {
            // Cancelling iteration (including a page turn) leaves the SDK microphone open until we stop it.
            _ = try? await mic.stop()
            throw error
        }
    }

    private func forward(_ event: TilawaEvent, to events: RecitationEvents) {
        switch event {
        case .position(let position) where position.state == .locked:
            guard let candidate = position.observed.first else { return }
            let word = candidate.word
            let start = candidate.span.start
            events.heard(
                surah: Int32(word.surah),
                ayah: Int32(word.ayah),
                word: Int32(word.word),
                startAyah: Int32(start.ayah),
                startWord: Int32(start.word)
            )
        case .checker(let check):
            guard [.confirmed, .resolved, .uncertain].contains(check.state) else { return }
            let word = check.location
            events.check(
                id: check.id,
                surah: Int32(word.surah),
                ayah: Int32(word.ayah),
                word: Int32(word.word),
                errorClass: check.errorClass.rawValue,
                confirmed: check.state == .confirmed
            )
        default:
            break
        }
    }
}
