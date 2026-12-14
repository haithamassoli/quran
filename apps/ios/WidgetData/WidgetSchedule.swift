import Foundation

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
    static var file: URL? {
        guard let group = Bundle.main.object(forInfoDictionaryKey: "ReminderAppGroup") as? String else { return nil }
        return FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)?
            .appendingPathComponent("prayer-days.json")
    }

    static func load() -> [Self] {
        guard let file, let data = try? Data(contentsOf: file) else { return [] }
        return (try? JSONDecoder().decode([Self].self, from: data)) ?? []
    }
}

enum ReminderRoute {
    static let url = URL(string: "aywabayan://reminders")
}
