import Foundation

// What the widget «وردي» and the app keep for each other in the App Group. What it shows is in `WirdCards.swift`.

/// The days the app wrote, from the Saturday of the week to weeks ahead.
enum WirdStore {
    /// Nil before the app wrote any, or for a file of another version; empty without a wird.
    static func load() -> [SavedWirdDay]? { ReadingStore.load(.dailyWird) }

    /// The day `day` among those saved, and the week it belongs to, Saturday first: nil for a day not written.
    static func week(of day: Int, in days: [SavedWirdDay]) -> (today: SavedWirdDay, week: [SavedWirdDay?])? {
        guard let today = days.first(where: { $0.day == day }) else { return nil }
        let start = weekStart(day)
        let week = (start..<start + 7).map { one in days.first { $0.day == one } }
        return (today, week)
    }

    /// The pages pressed on the days before `day` that the app does not have yet, from the day its khatma began on.
    static func pagesBefore(_ day: Int, in days: [SavedWirdDay], counts: [Int: [String: Int]]) -> Int {
        let since = days.first { $0.day == day }?.rows.map(\.since).max() ?? 0
        return days.filter { $0.day < day && $0.day >= since }.reduce(0) { sum, one in
            let more = one.rows.first { $0.tap == WirdTaps.pages }?.pending(counts[one.day] ?? [:]) ?? 0
            // Of pages taken back, the khatma gives up only its own, on its day off too.
            return sum + max(more, -(one.rows.first { $0.id == WirdTaps.khatma }?.byHand ?? 0))
        }
    }

    /// The row a button of `wird` is about, and the day a press on it counts for. An amount is read `today`. A widget
    /// not drawn again since midnight still shows a surah of the day `shown`: a mark is of that day where today does
    /// not ask for the surah, and one taken back is the one the reader sees. As `WirdCenter.tap`.
    static func pressed(
        _ wird: String, back: Bool, shown: Int, today: Int, in days: [SavedWirdDay]
    ) -> (day: SavedWirdDay, row: SavedWirdRow)? {
        func row(on day: Int) -> (day: SavedWirdDay, row: SavedWirdRow)? {
            guard let day = days.first(where: { $0.day == day }),
                  let row = day.rows.first(where: { $0.id == wird }) else { return nil }
            return (day, row)
        }
        let now = row(on: today)
        // 0 comes from a widget that an older version drew.
        guard (1..<max(today, 1)).contains(shown), let then = row(on: shown), WirdTaps.isSurah(then.row.tap) else {
            return now
        }
        // While it waits for another day it has no count.
        return back || now.map { !WirdTaps.isSurah($0.row.tap) } ?? true ? then : now
    }

    /// The Saturday on or before `day`; 1970-01-01, day 0, was a Thursday. As `weekStart` of the shared core.
    static func weekStart(_ day: Int) -> Int {
        let saturday = 2
        let since = (day - saturday) % 7
        return day - (since < 0 ? since + 7 : since)
    }
}

/// The presses of the widget's buttons, a running count per day and name, in units (`step` a press): «pages», «minutes»
/// and «tafsir», each with a «.back» for what was taken back, and «surah.18», odd while it is marked as read.
///
/// The extension is the only writer, and it only ever adds: the app reads the counts and the record keeps what it took
/// in (`tapped`), so a press made while the app reads is never lost, and nothing has to be reset. The widget can be
/// pressed for as long as the app wrote days ahead, so the counts are kept for that long, whether the app ran or not.
enum WirdTaps {
    static let pages = "pages"
    static let back = ".back"
    /// What its row is called.
    static let khatma = "khatma"
    private static let amounts = [pages, "minutes", "tafsir"]
    private static let surah = "surah."
    /// How many days ahead the app writes (`WirdWords`).
    static let days = 40
    private static let prefix = "wird.tapped."

    static func isSurah(_ tap: String) -> Bool { tap.hasPrefix(surah) }
    static func knows(_ tap: String) -> Bool { isSurah(tap) || amounts.contains(tap) }

    static func key(day: Int, tap: String) -> String { prefix + "\(day).\(tap)" }

    /// Every count there is, by day and name.
    static func all(in defaults: UserDefaults = AppGroup.defaults) -> [Int: [String: Int]] {
        var all = [Int: [String: Int]]()
        for (key, value) in defaults.dictionaryRepresentation() where key.hasPrefix(prefix) {
            // The name of a count has a dot too.
            let parts = key.dropFirst(prefix.count).split(separator: ".", maxSplits: 1)
            guard parts.count == 2, let day = Int(parts[0]), let count = value as? Int, count > 0 else { continue }
            all[day, default: [:]][String(parts[1])] = count
        }
        return all
    }

    /// The counts up to `today`, a day after the other, for the record to take in. One of a day still to come, of a
    /// reader who flew west since, waits for its day.
    static func recent(
        today: Int,
        in defaults: UserDefaults = AppGroup.defaults
    ) -> [(day: Int, counts: [String: Int])] {
        all(in: defaults).filter { $0.key <= today }.sorted { $0.key < $1.key }.map { ($0.key, $0.value) }
    }

    /// One press on the button of `row`, or on what takes it back, and drops the counts of days long over. Returns
    /// whether it changed anything: a surah already as wanted, as after a double press, stays as it is.
    @MainActor
    static func press(
        _ row: SavedWirdRow,
        back: Bool,
        on day: Int,
        in defaults: UserDefaults = AppGroup.defaults
    ) -> Bool {
        let counts = all(in: defaults)[day] ?? [:]
        let shown = row.shown(counts: counts, pages: 0, earlier: 0)
        guard shown.counts else { return false }
        let count = counts[row.tap] ?? 0
        if shown.isSurah {
            // Read in the app it is no mark to take back.
            guard back ? shown.byHand > 0 : !shown.isDone else { return false }
            let next = max(count, row.tapped) + 1
            defaults.set(next.isMultiple(of: 2) == back ? next : next + 1, forKey: key(day: day, tap: row.tap))
        } else {
            let units = back ? min(row.step, shown.byHand) : row.step
            guard units > 0 else { return false }
            // A count behind the record goes on from what the record has, or the press would be one it knows already.
            let tap = back ? row.tap + Self.back : row.tap
            let before = max(counts[tap] ?? 0, back ? row.tappedBack : row.tapped)
            defaults.set(before + units, forKey: key(day: day, tap: tap))
        }
        for old in defaults.dictionaryRepresentation().keys where old.hasPrefix(prefix) {
            let saved = old.dropFirst(prefix.count).split(separator: ".").first.flatMap { Int($0) }
            if let saved, saved < day - days { defaults.removeObject(forKey: old) }
        }
        return true
    }
}

/// Holds the rows where they were for a moment after a press. A wird that is done goes under those still to read, and
/// if it did so at once a second quick press would hit the one that took its place.
struct WirdOrder: Codable, Equatable, Sendable {
    let day: Int
    let ids: [String]
    /// The wird that was pressed, which a widget of one wird goes on showing until then.
    let pressed: String
    let until: Date

    static let hold: TimeInterval = 10
    private static let key = "wird.order"

    static func load(day: Int, at date: Date, in defaults: UserDefaults = AppGroup.defaults) -> Self? {
        let order = defaults.data(forKey: key).flatMap { try? JSONDecoder().decode(Self.self, from: $0) }
        return order.flatMap { $0.day == day && date < $0.until ? $0 : nil }
    }

    @MainActor
    func save(in defaults: UserDefaults = AppGroup.defaults) {
        // Without it the rows only move sooner.
        defaults.set(try? JSONEncoder().encode(self), forKey: Self.key)
    }

    /// `rows` as in `ids`; one that is not among them stays behind those that are.
    static func sorted(_ rows: [WirdRow], as ids: [String]) -> [WirdRow] {
        ids.compactMap { id in rows.first { $0.id == id } } + rows.filter { !ids.contains($0.id) }
    }
}
