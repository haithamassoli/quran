import Shared
import WidgetKit

/// The app's side of the player widget. The shared listening code reports each change of the recitation here; this
/// writes it to the App Group for the extension and asks WidgetKit to redraw only the player. While the voice plays
/// the app holds an audio session, and WidgetKit does not count those reloads against the widget's budget.
@MainActor
final class RecitationWidgets: @preconcurrency RecitationWidgetHost {
    static let shared = RecitationWidgets()

    /// The card the widget has. Every start reports the one it finds there again, and a reload starts the extension.
    /// Nil after one that could not be stored: the next report of it tries again.
    private var shown: RecitationCard?

    /// Call once Koin has started.
    func start() {
        RecitationActions.perform = { action in
            // A command that throws is lost with its process; the widget shows what the controller reports next.
            try? await RecitationRemote.shared.perform(command: action.command)
        }
        if let card = RecitationStore.load() {
            shown = card
            // A process that just started recites nothing. A card the last one left on «playing» would offer a
            // pause button that does nothing.
            if card.playing { write(card.paused()) }
        } else {
            // Nothing to show yet: the controller restores where the reader left off and reports it.
            RecitationRemote.shared.start()
        }
    }

    func show(snapshot: RecitationSnapshot) {
        let card = RecitationCard(
            surah: Int(snapshot.surah),
            ayah: Int(snapshot.ayah),
            ayahCount: Int(snapshot.ayahCount),
            progress: Double(snapshot.progress),
            surahName: snapshot.surahName,
            reciter: snapshot.reciter,
            playing: snapshot.playing,
            failed: snapshot.failed,
            hasPrevious: snapshot.hasPrevious,
            hasNext: snapshot.hasNext,
            written: .now
        )
        if shown?.shows(card) != true { write(card) }
    }

    private func write(_ card: RecitationCard) {
        shown = RecitationStore.save(card) ? card : nil
        reload()
    }

    func hasArtwork(surah: Int32, design: Int32) -> Bool {
        RecitationStore.hasCover(of: Int(surah), design: Int(design))
    }

    func showArtwork(surah: Int32, png: Data, design: Int32) {
        RecitationStore.saveCover(png, of: Int(surah), design: Int(design))
        reload()
    }

    private func reload() {
        WidgetCenter.shared.reloadTimelines(ofKind: RecitationStore.kind)
    }
}

private extension RecitationAction {
    var command: RecitationCommand {
        switch self {
        case .play: .play
        case .pause: .pause
        case .previous: .previous
        case .next: .next
        }
    }
}
