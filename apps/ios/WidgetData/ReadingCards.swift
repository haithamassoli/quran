import Foundation

/// What the widgets of the reading show, written by the app as the shared code reports it. The extension reads it from
/// the App Group and never loads the Kotlin framework, the database or the Quran pack.
struct SavedBookmark: Codable, Equatable, Sendable {
    let title: String
    /// «red», «yellow»…: the bookmark's colour as the app stores it.
    let color: String
    let reference: String
    let link: String
}

/// «ورد اليوم» on one calendar day, in days since 1970-01-01.
struct SavedWird: Codable, Equatable, Sendable {
    let day: Int
    let done: Int
    let total: Int
    let detail: String
}

struct SavedAyah: Codable, Equatable, Sendable {
    let text: String
    let reference: String
    let link: String
}

/// The whole cycle of «آية اليوم», one ayah a day.
struct SavedAyahs: Codable, Equatable, Sendable {
    let edition: Int
    let ayahs: [SavedAyah]

    /// The place in the cycle of the calendar day `day`. The app's own sample of the widget counts the same way.
    func index(on day: Int) -> Int? {
        guard !ayahs.isEmpty else { return nil }
        let index = day % ayahs.count
        return index < 0 ? index + ayahs.count : index
    }
}

/// The plan and the ayah change at the device's own midnight, not at that of the city of the prayer times.
enum LocalDay {
    static func number(of date: Date, in zone: TimeZone = .current) -> Int {
        let local = date.timeIntervalSince1970 + Double(zone.secondsFromGMT(for: date))
        return Int((local / 86_400).rounded(.down))
    }

    /// `now` and the next midnights, for a timeline of `count` days. Midnight is not 24 hours away on the nights the
    /// clocks change, and where they change at midnight a day starts at one: a day added to such a start is not one.
    static func starts(from now: Date, count: Int, calendar: Calendar = .current) -> [Date] {
        let today = calendar.startOfDay(for: now)
        return [now] + (1..<max(count, 1)).compactMap { days in
            calendar.date(byAdding: .day, value: days, to: today).map(calendar.startOfDay(for:))
        }
    }
}

enum ReadingStore {
    enum Kind: String {
        case bookmarks, wird, ayah
    }

    /// The two shapes an ayah is drawn in, for the small and the medium widget. The pack's font draws it in the app,
    /// in points of the room the label and the reference leave on an iPhone; other sizes scale the picture to fit.
    enum Shape: String, CaseIterable {
        case small, medium

        var size: CGSize {
            switch self {
            case .small: CGSize(width: 137, height: 96)
            case .medium: CGSize(width: 328, height: 96)
            }
        }

        var largestText: CGFloat { self == .small ? 22 : 26 }
        static let scale: CGFloat = 3
    }

    private static var folder: URL? {
        guard let group = Bundle.main.object(forInfoDictionaryKey: "ReminderAppGroup") as? String else { return nil }
        return FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)?
            .appendingPathComponent("reading", isDirectory: true)
    }

    private static func file(_ kind: Kind) -> URL? { folder?.appendingPathComponent("\(kind.rawValue).json") }

    /// Nil before the app wrote any, or for a file of another version: the widget then asks for the app.
    static func load<Card: Decodable>(_ kind: Kind) -> Card? {
        guard let file = file(kind), let data = try? Data(contentsOf: file) else { return nil }
        return try? JSONDecoder().decode(Card.self, from: data)
    }

    static func save<Card: Encodable>(_ card: Card, as kind: Kind) throws {
        guard let folder, let file = file(kind) else { return }
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        // Atomic: the extension may read while the app writes.
        try JSONEncoder().encode(card).write(to: file, options: .atomic)
    }

    /// Named after the edition too, so that a cycle being replaced never shows an ayah over another's reference.
    static func picture(_ index: Int, _ shape: Shape, edition: Int) -> URL? {
        folder?.appendingPathComponent("\(prefix(edition))\(index)-\(shape.rawValue).png")
    }

    static func savePicture(_ png: Data, _ index: Int, _ shape: Shape, edition: Int) throws {
        guard let folder, let file = picture(index, shape, edition: edition) else { return }
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try png.write(to: file, options: .atomic)
    }

    static func removePictures(exceptOf edition: Int) {
        guard let folder else { return }
        let files = (try? FileManager.default.contentsOfDirectory(atPath: folder.path)) ?? []
        for file in files where file.hasSuffix(".png") && !file.hasPrefix(prefix(edition)) {
            try? FileManager.default.removeItem(at: folder.appendingPathComponent(file))
        }
    }

    private static func prefix(_ edition: Int) -> String { "ayah-\(edition)-" }
}

/// Carries a link of the shared `AppShortcuts` through a widget's URL, «aywabayan://open?link=bookmark:3».
enum ReadingRoute {
    static func url(_ link: String) -> URL? {
        var url = URLComponents()
        url.scheme = "aywabayan"
        url.host = "open"
        url.queryItems = [URLQueryItem(name: "link", value: link)]
        return url.url
    }

    static func link(in url: URL) -> String? {
        guard url.scheme == "aywabayan", url.host == "open" else { return nil }
        return URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems?.first { $0.name == "link" }?.value
    }
}
