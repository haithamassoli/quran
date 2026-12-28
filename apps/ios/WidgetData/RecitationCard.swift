import AppIntents
import Foundation

/// What the player widget shows of the recitation, written by the app as the shared listening code reports it. The
/// extension reads it from the App Group and never loads the Kotlin framework.
struct RecitationCard: Codable, Equatable, Sendable {
    let surah: Int
    let ayah: Int
    /// The ayahs of the surah, also while a part of it is recited.
    let ayahCount: Int
    /// The listening slider's fraction, of the surah or of the excerpt being heard.
    let progress: Double
    /// «البقرة», without «سورة».
    let surahName: String
    let reciter: String
    private(set) var playing: Bool
    let failed: Bool
    let hasPrevious: Bool
    let hasNext: Bool
    /// When the app wrote it. A card left on «playing» by an app that ended is only believed for a while.
    private(set) var written: Date

    func paused() -> Self {
        var card = self
        card.playing = false
        return card
    }

    /// Whether the widget would look the same with `other`. One that plays is always worth writing again, for its time.
    func shows(_ other: Self) -> Bool {
        var card = self
        card.written = other.written
        return !playing && card == other
    }
}

extension RecitationCard {
    /// Versions up to 1.5.0 kept neither the progress nor the steps, and told them from the rest and this.
    private enum EarlierKeys: CodingKey {
        case shuffled
    }

    private static let surahs = 114

    /// The widget shows a card an earlier version wrote until the app writes again.
    init(from decoder: any Decoder) throws {
        let card = try decoder.container(keyedBy: CodingKeys.self)
        let earlier = try decoder.container(keyedBy: EarlierKeys.self)
        let shuffled = try earlier.decodeIfPresent(Bool.self, forKey: .shuffled) ?? false
        let surah = try card.decode(Int.self, forKey: .surah)
        let ayah = try card.decode(Int.self, forKey: .ayah)
        let count = try card.decode(Int.self, forKey: .ayahCount)
        self.init(
            surah: surah,
            ayah: ayah,
            ayahCount: count,
            progress: try card.decodeIfPresent(Double.self, forKey: .progress)
                ?? (count <= 1 ? 1 : Double(ayah - 1) / Double(count - 1)),
            surahName: try card.decode(String.self, forKey: .surahName),
            reciter: try card.decode(String.self, forKey: .reciter),
            playing: try card.decode(Bool.self, forKey: .playing),
            failed: try card.decode(Bool.self, forKey: .failed),
            hasPrevious: try card.decodeIfPresent(Bool.self, forKey: .hasPrevious) ?? (shuffled || surah > 1),
            hasNext: try card.decodeIfPresent(Bool.self, forKey: .hasNext) ?? (shuffled || surah < Self.surahs),
            written: try card.decode(Date.self, forKey: .written)
        )
    }
}

/// The card and the cover of its surah, in the App Group. The cover file is named after its surah, so the widget
/// never shows one surah's cover beside another's title while the app is still drawing the new one.
enum RecitationStore {
    static let kind = "recitation"
    static let url = URL(string: "aywabayan://listening")

    private static var folder: URL? { AppGroup.folder?.appendingPathComponent("recitation", isDirectory: true) }

    private static var cardFile: URL? { folder?.appendingPathComponent("card.json") }

    static func load() -> RecitationCard? { AppGroup.load(cardFile) }

    /// Whether the card is stored.
    static func save(_ card: RecitationCard) -> Bool {
        guard let cardFile else { return false }
        return (try? AppGroup.save(JSONEncoder().encode(card), to: cardFile)) != nil
    }

    static func cover(of surah: Int) -> URL? {
        guard let file = folder?.appendingPathComponent("cover-\(surah).png"),
              FileManager.default.fileExists(atPath: file.path) else { return nil }
        return file
    }

    /// Whether the cover of `surah` is there in the `design` the app draws now. An update of the app may change that.
    static func hasCover(of surah: Int, design: Int) -> Bool {
        AppGroup.defaults.integer(forKey: designKey) == design && cover(of: surah) != nil
    }

    /// The number of the design the one cover on disk is drawn in.
    private static let designKey = "recitation.coverDesign"

    /// Keeps only the newest cover: the widget shows one surah at a time.
    static func saveCover(_ png: Data, of surah: Int, design: Int) {
        guard let folder else { return }
        let manager = FileManager.default
        let name = "cover-\(surah).png"
        // Not the old design's number beside a cover that could not be written.
        AppGroup.defaults.removeObject(forKey: designKey)
        do { try AppGroup.save(png, to: folder.appendingPathComponent(name)) } catch { return }
        AppGroup.defaults.set(design, forKey: designKey)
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
