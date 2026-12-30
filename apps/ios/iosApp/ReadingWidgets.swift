import OSLog
import Shared
import WidgetKit

/// The app's side of the widgets of the reading: writes what the shared code reports to the App Group and asks
/// WidgetKit to redraw the one that changed.
@MainActor
final class ReadingWidgets: @preconcurrency ReadingWidgetHost {
    static let shared = ReadingWidgets()
    private var drawing: Task<Void, Never>?

    func showBookmarks(cards: [BookmarkCard]) {
        ReadingStore.update(.bookmarks, to: cards.map {
            SavedBookmark(title: $0.title, color: $0.color, reference: $0.reference, link: $0.link)
        })
    }

    func showWird(days: [WirdDay]) {
        ReadingStore.update(.wird, to: days.map {
            SavedWird(day: Int($0.day), done: Int($0.done), total: Int($0.total), detail: $0.detail)
        })
    }

    func hasAyahs(edition: Int32) -> Bool {
        let saved: SavedAyahs? = ReadingStore.load(.ayah)
        return saved?.edition == Int(edition)
    }

    /// Draws every ayah once for an edition, a few milliseconds each on a background thread. The list is written last:
    /// an app that ends halfway leaves the widget as it was and starts over at the next launch.
    func showAyahs(edition: Int32, ayahs: [DailyAyah]) {
        guard drawing == nil else { return }
        let edition = Int(edition)
        drawing = Task {
            defer { drawing = nil }
            do {
                for (index, ayah) in ayahs.enumerated() {
                    for shape in ReadingStore.Shape.allCases {
                        guard let png = try await picture(of: ayah, shape) else { return }
                        // The task runs on the main actor, as this class does: 120 files are not written there.
                        try await Task.detached(priority: .utility) {
                            try ReadingStore.savePicture(png, index, shape, edition: edition)
                        }.value
                    }
                }
                let saved = ayahs.map { SavedAyah(text: $0.text, reference: $0.reference, link: $0.link) }
                ReadingStore.update(.ayah, to: SavedAyahs(edition: edition, ayahs: saved))
                ReadingStore.removePictures(exceptOf: edition)
            } catch {
                log.error("Could not store the ayahs of the widget: \(error)")
            }
        }
    }

    private func picture(of ayah: DailyAyah, _ shape: ReadingStore.Shape) async throws -> Data? {
        let scale = ReadingStore.Shape.scale
        return try await AyahPictureKt.ayahPicture(
            ayah: ayah,
            width: Int32(shape.size.width * scale),
            height: Int32(shape.size.height * scale),
            largest: Int32(shape.largestText * scale)
        )
    }
}

extension ReadingStore {
    /// The same cards are reported again at every launch: only a difference is worth a reload.
    @MainActor
    static func update<Card: Codable & Equatable>(_ kind: Kind, to card: Card) {
        let saved: Card? = load(kind)
        guard saved != card else { return }
        do {
            try save(card, as: kind)
            WidgetCenter.shared.reloadTimelines(ofKind: kind.rawValue)
            if kind == .dailyWird { WidgetCenter.shared.reloadTimelines(ofKind: Kind.oneWird.rawValue) }
        } catch {
            log.error("Could not store what a widget shows: \(error)")
        }
    }
}

private let log = Logger(subsystem: "aywabayan", category: "ReadingWidgets")
