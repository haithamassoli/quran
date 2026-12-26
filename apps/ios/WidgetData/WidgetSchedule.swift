import Foundation

/// The container and the settings the app shares with its widget extension; both Info.plist files name the group.
enum AppGroup {
    private static var identifier: String? { Bundle.main.object(forInfoDictionaryKey: "ReminderAppGroup") as? String }

    static var folder: URL? {
        identifier.flatMap { FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: $0) }
    }

    /// The settings shared with the extension; the app's own outside a group (the unit tests).
    static var defaults: UserDefaults { identifier.flatMap { UserDefaults(suiteName: $0) } ?? .standard }

    /// Nil before the app wrote `file`, or for one of another version: the widget then asks for the app.
    static func load<Content: Decodable>(_ file: URL?) -> Content? {
        guard let file, let data = try? Data(contentsOf: file) else { return nil }
        return try? JSONDecoder().decode(Content.self, from: data)
    }

    static func save(_ data: Data, to file: URL?) throws {
        guard let file else { return }
        try FileManager.default.createDirectory(at: file.deletingLastPathComponent(), withIntermediateDirectories: true)
        // Atomic: the extension may read while the app writes.
        try data.write(to: file, options: .atomic)
    }
}

/// Both targets read these small snapshots. The extension never loads the Kotlin framework or the Quran pack.
struct WidgetDay: Codable, Equatable, Sendable {
    struct Prayer: Codable, Equatable, Sendable {
        let name: String
        let time: String
        let date: Date
    }

    enum Display: String, Codable, Sendable { case countdown, timetable }

    let start: Date
    let city: String
    let prayers: [Prayer]
    let dhikr: String
    let dua: String
    // Older snapshots always showed the countdown.
    let display: Display?

    // The app precomputes the boundaries in the chosen city's time zone. Never infer tomorrow by adding 24 hours.
    static var file: URL? { AppGroup.folder?.appendingPathComponent("prayer-days.json") }

    static func load() -> [Self] {
        guard let file, let data = try? Data(contentsOf: file) else { return [] }
        return decode(data)
    }

    /// A file this version cannot read counts as no days: the widgets ask the reader to open the app, which then
    /// writes a new one. Apart from `load()` so the unit tests can read a file as the extension does.
    static func decode(_ data: Data) -> [Self] {
        (try? JSONDecoder().decode([Self].self, from: data)) ?? []
    }
}

/// Separate keys let the app and extension count taps without overwriting one another's progress.
enum TasbihStore {
    static let kind = "tasbih"
    enum Source: String {
        case app = "tasbih.app"
        case widget = "tasbih.widget"
    }

    static var westernDigits: Bool {
        get { AppGroup.defaults.bool(forKey: "westernDigits") }
        set { AppGroup.defaults.set(newValue, forKey: "westernDigits") }
    }

    static func total(from source: Source) -> Int {
        let store = AppGroup.defaults
        // Only the extension has access to the counter from before the app shared the widget's progress.
        let legacy = "tasbih.legacy"
        if source == .widget, store.object(forKey: legacy) == nil {
            store.set(UserDefaults.standard.integer(forKey: kind), forKey: legacy)
        }
        return store.integer(forKey: legacy) + store.integer(forKey: Source.app.rawValue)
            + store.integer(forKey: Source.widget.rawValue)
    }

    @MainActor
    static func increment(from source: Source) {
        let store = AppGroup.defaults
        store.set(store.integer(forKey: source.rawValue) + 1, forKey: source.rawValue)
    }
}

enum ReminderRoute {
    static let url = URL(string: "aywabayan://reminders")
}
