import Foundation
import WidgetKit

struct PrayerEntry: TimelineEntry {
    let date: Date
    let today: WidgetDay?
    let next: WidgetDay.Prayer?
    /// When the prayer before `next` was, if the file goes back that far.
    var previous: Date?
}

/// A timeline entry at each prayer changes the highlight and rolls over to tomorrow's fajr after isha.
/// The system renders the countdown, so there are no per-second or per-minute wakeups.
struct PrayerTimeline: TimelineProvider {
    let showPrayerTimes: Bool

    func placeholder(in context: Context) -> PrayerEntry {
        PrayerEntry(date: .now, today: nil, next: nil)
    }

    func getSnapshot(in context: Context, completion: @escaping (PrayerEntry) -> Void) {
        completion(entries(days: WidgetDay.load(), now: .now)[0])
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<PrayerEntry>) -> Void) {
        let entries = entries(days: WidgetDay.load(), now: .now)
        completion(Timeline(entries: entries, policy: entries.count > 1 ? .atEnd : .never))
    }

    // Only display dates with a known next midnight. An expired cache should prompt a refresh rather than
    // displaying yesterday's prayer times. A new file causes the host to reload the timeline.
    func entries(days: [WidgetDay], now: Date) -> [PrayerEntry] {
        let expired = PrayerEntry(date: now, today: nil, next: nil)
        guard let index = days.lastIndex(where: { $0.start <= now }), index + 1 < days.count else { return [expired] }
        let end = min(index + 3, days.count - 1)
        var entries = [PrayerEntry]()
        for day in index..<end {
            let today = days[day]
            let tomorrow = days[day + 1]
            var boundaries = [max(now, today.start)]
            if showPrayerTimes {
                boundaries += today.prayers.map(\.date).filter { $0 > now && $0 < tomorrow.start }
            }
            for date in boundaries {
                let next = today.prayers.first { $0.date > date } ?? tomorrow.prayers.first
                let last = today.prayers.last { $0.date <= date } ?? (day > 0 ? days[day - 1].prayers.last : nil)
                entries.append(PrayerEntry(date: date, today: today, next: next, previous: last?.date))
            }
        }
        let last = end == days.count - 1 ? nil : days[end]
        let isha = days[end - 1].prayers.last?.date
        entries.append(PrayerEntry(date: days[end].start, today: last, next: last?.prayers.first, previous: isha))
        return entries
    }
}
