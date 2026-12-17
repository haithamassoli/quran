import AppIntents
import Foundation

/// What the player widget shows of the recitation, written by the app as the shared listening code reports it. The
/// extension reads it from the App Group and never loads the Kotlin framework.
struct RecitationCard: Codable, Equatable, Sendable {
    static let surahs = 114

    let surah: Int
    let ayah: Int
    let ayahCount: Int
    /// «البقرة», without «سورة».
    let surahName: String
    let reciter: String
    let playing: Bool
    let failed: Bool
    /// When the app wrote it. A card left on «playing» by an app that ended is only believed for a while.
    let written: Date

    /// The listening slider's fraction: the first ayah is the start of the bar and the last its end.
    var progress: Double { ayahCount <= 1 ? 1 : Double(ayah - 1) / Double(ayahCount - 1) }
    var hasPrevious: Bool { surah > 1 }
    var hasNext: Bool { surah < Self.surahs }

    func paused() -> Self {
        Self(
            surah: surah, ayah: ayah, ayahCount: ayahCount, surahName: surahName, reciter: reciter, playing: false,
            failed: failed, written: written
        )
    }
}

/// The card and the cover of its surah, in the App Group. The cover file is named after its surah, so the widget
/// never shows one surah's cover beside another's title while the app is still drawing the new one.
enum RecitationStore {
    static let kind = "recitation"
    static let url = URL(string: "aywabayan://listening")

    private static var folder: URL? {
        guard let group = Bundle.main.object(forInfoDictionaryKey: "ReminderAppGroup") as? String else { return nil }
        return FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)?
            .appendingPathComponent("recitation", isDirectory: true)
    }

    private static var cardFile: URL? { folder?.appendingPathComponent("card.json") }

    static func load() -> RecitationCard? {
        guard let cardFile, let data = try? Data(contentsOf: cardFile) else { return nil }
        return try? JSONDecoder().decode(RecitationCard.self, from: data)
    }

    static func save(_ card: RecitationCard) {
        guard let folder, let cardFile, let data = try? JSONEncoder().encode(card) else { return }
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        // Atomic: the extension may read while the app writes.
        try? data.write(to: cardFile, options: .atomic)
    }

    static func cover(of surah: Int) -> URL? {
        guard let file = folder?.appendingPathComponent("cover-\(surah).png"),
              FileManager.default.fileExists(atPath: file.path) else { return nil }
        return file
    }

    /// Keeps only the newest cover: the widget shows one surah at a time.
    static func saveCover(_ png: Data, of surah: Int) {
        guard let folder else { return }
        let manager = FileManager.default
        try? manager.createDirectory(at: folder, withIntermediateDirectories: true)
        let name = "cover-\(surah).png"
        try? png.write(to: folder.appendingPathComponent(name), options: .atomic)
        let old = (try? manager.contentsOfDirectory(atPath: folder.path)) ?? []
        for file in old where file.hasPrefix("cover-") && file != name {
            try? manager.removeItem(at: folder.appendingPathComponent(file))
        }
    }
}

/// Play and pause are separate on purpose: a widget the system has not redrawn yet may still show the pause button
/// of a recitation that ended with the app, and pressing it must not start one.
enum RecitationAction: String, Sendable {
    case play, pause, previous, next
}

/// A button of the player widget. The system performs an audio playback intent in the app's process, launching it
/// in the background if needed, so it can start the voice; the extension has no player.
@available(iOS 17.0, *)
struct ControlRecitation: AudioPlaybackIntent {
    static var title: LocalizedStringResource { "التحكم بالتلاوة" }
    static var isDiscoverable: Bool { false }

    @Parameter(title: "الأمر")
    var action: String

    init() {}

    init(_ action: RecitationAction) {
        self.action = action.rawValue
    }

    @MainActor
    func perform() async throws -> some IntentResult {
        if let action = RecitationAction(rawValue: action) {
            await RecitationActions.perform?(action)
        }
        return .result()
    }
}

@MainActor
enum RecitationActions {
    /// Set by the app, which hands the command to the shared listening code.
    static var perform: ((RecitationAction) async -> Void)?
}
