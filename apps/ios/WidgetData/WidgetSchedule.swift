import Foundation

/// The container and the settings the app shares with its widget extension; both Info.plist files name the group.
enum AppGroup {
    static var identifier: String? { Bundle.main.object(forInfoDictionaryKey: "ReminderAppGroup") as? String }

    static var folder: URL? {
        identifier.flatMap { FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: $0) }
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

    private static var defaults: UserDefaults {
        guard let group = AppGroup.identifier, let suite = UserDefaults(suiteName: group) else { return .standard }
        return suite
    }

    static var westernDigits: Bool {
        get { defaults.bool(forKey: "westernDigits") }
        set { defaults.set(newValue, forKey: "westernDigits") }
    }

    static func total(from source: Source) -> Int {
        let store = defaults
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
        let store = defaults
        store.set(store.integer(forKey: source.rawValue) + 1, forKey: source.rawValue)
    }
}

enum ReminderRoute {
    static let url = URL(string: "aywabayan://reminders")
}
