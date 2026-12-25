import Foundation

/// What the widget «وردي» shows, as the shared `WirdCenter` reports it (`WirdCardDay`), and the taps of its +.
///
/// The extension has no Kotlin and cannot reach the record. It counts its own taps in the App Group, and the app takes
/// them in (`WirdWidgetHost.tapped`) the next time it plans the reminders or comes to the front. Until then a day shows
/// its saved value with the taps the record does not have yet: `value + (counted - tapped)`.
struct SavedWirdDay: Codable, Equatable, Sendable {
    /// Days since 1970-01-01, the device's own (`LocalDay`).
    let day: Int
    /// «none», «open», «rest», «paused», «done», «due», «part» or «missed».
    let state: String
    let value: Int
    /// 0 for a wird without an amount.
    let target: Int
    let detail: String
    let done: String
    /// «pages», «minutes» or «tafsir»: what the + adds, `step` at a time.
    let tap: String
    let step: Int
    /// The taps of this day, in units of `tap`, that `value` already includes.
    let tapped: Int
    /// Nothing but this wird is still to be read that day.
    let alone: Bool

    /// The day with `counted` units of `tap` the widget counted on it, those the record has and those it has not.
    func shown(counted: Int) -> WirdShown {
        let value = value + max(0, counted - tapped)
        let finished = state == "done" || (target > 0 && value >= target)
        let mark: WirdShown.Mark = switch state {
        case _ where finished: .done
        case "none", "rest", "paused": .off
        // An open wird is never judged: having read is all it asks.
        case "open": value > 0 ? .done : .due
        default: value > 0 ? .part(Double(value) / Double(max(target, 1))) : .due
        }
        return WirdShown(value: value, target: target, mark: mark, text: finished ? done : detail)
    }
}

/// A day as the widget draws it.
struct WirdShown: Equatable, Sendable {
    enum Mark: Equatable, Sendable {
        /// A check in a full ring.
        case done
        /// A ring filled this far.
        case part(Double)
        /// An empty ring: something is asked and nothing read yet.
        case due
        /// A dash: a day off, paused, or without the wird.
        case off
    }

    let value: Int
    let target: Int
    let mark: Mark
    /// Under the number: «من ١٥ دقيقة», or «أتممت وردك».
    let text: String

    var finished: Bool { mark == .done }

    /// How far the ring is filled. A wird without an amount fills it once anything is read.
    var progress: Double {
        target > 0 ? min(1, Double(value) / Double(target)) : (value > 0 ? 1 : 0)
    }
}

/// The days the app wrote, from the Saturday of the week to weeks ahead.
enum WirdStore {
    /// The widget's kind. The memorization widget keeps «wird» (`ReadingStore.Kind.wird`), so placed ones survive.
    static let kind = "daily-wird"

    private static var file: URL? { AppGroup.folder?.appendingPathComponent("reading/daily-wird.json") }

    /// Nil before the app wrote any, or for a file of another version; empty without a wird.
    static func load() -> [SavedWirdDay]? {
        guard let file, let data = try? Data(contentsOf: file) else { return nil }
        return try? JSONDecoder().decode([SavedWirdDay].self, from: data)
    }

    static func save(_ days: [SavedWirdDay]) throws {
        guard let file else { return }
        try FileManager.default.createDirectory(
            at: file.deletingLastPathComponent(), withIntermediateDirectories: true
        )
        // Atomic: the extension may read while the app writes.
        try JSONEncoder().encode(days).write(to: file, options: .atomic)
    }

    /// The day `day` among those saved, and the week it belongs to, Saturday first: nil for a day not written.
    static func week(of day: Int, in days: [SavedWirdDay]) -> (today: SavedWirdDay, week: [SavedWirdDay?])? {
        guard let today = days.first(where: { $0.day == day }) else { return nil }
        let start = weekStart(day)
        let week = (start..<start + 7).map { one in days.first { $0.day == one } }
        return (today, week)
    }

    /// The Saturday on or before `day`; 1970-01-01, day 0, was a Thursday. As `weekStart` of the shared core.
    static func weekStart(_ day: Int) -> Int {
        let saturday = 2
        let since = (day - saturday) % 7
        return day - (since < 0 ? since + 7 : since)
    }
}

/// The taps of the widget's +, a running count per day and per kind of tap, in units (`step` a tap).
///
/// The extension is the only writer, and it only ever adds: the app reads the counts and the record keeps what it took
/// in (`tapped`), so a tap made while the app reads is never lost, and nothing has to be reset. Counts older than
/// the days the app reads are dropped as the extension writes.
enum WirdTaps {
    static let kinds = ["pages", "minutes", "tafsir"]
    /// How many days, today included, the app reads back.
    static let days = 7
    private static let prefix = "wird.tapped."

    static func key(day: Int, tap: String) -> String { prefix + "\(day).\(tap)" }

    static func count(day: Int, tap: String, in defaults: UserDefaults = AppGroup.defaults) -> Int {
        defaults.integer(forKey: key(day: day, tap: tap))
    }

    /// Adds `units` of `tap` to `day` and drops the counts of days the app no longer reads.
    @MainActor
    static func add(_ units: Int, of tap: String, on day: Int, in defaults: UserDefaults = AppGroup.defaults) {
        let key = key(day: day, tap: tap)
        defaults.set(defaults.integer(forKey: key) + units, forKey: key)
        for old in defaults.dictionaryRepresentation().keys where old.hasPrefix(prefix) {
            let parts = old.dropFirst(prefix.count).split(separator: ".")
            if let first = parts.first, let saved = Int(first), saved <= day - days {
                defaults.removeObject(forKey: old)
            }
        }
    }

    /// The counts of the last `days` days up to `today`, for the record to take in; days without a tap are left out.
    static func recent(
        today: Int,
        in defaults: UserDefaults = AppGroup.defaults
    ) -> [(day: Int, counts: [String: Int])] {
        (today - days + 1...today).compactMap { day in
            let counts = Dictionary(uniqueKeysWithValues: kinds.map { ($0, count(day: day, tap: $0, in: defaults)) })
            return counts.values.contains { $0 > 0 } ? (day, counts) : nil
        }
    }
}

extension AppGroup {
    /// The settings shared with the extension; the app's own outside a group (the unit tests).
    static var defaults: UserDefaults {
        identifier.flatMap { UserDefaults(suiteName: $0) } ?? .standard
    }
}
