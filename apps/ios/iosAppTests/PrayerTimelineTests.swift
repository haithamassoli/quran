import Foundation
import Testing

/// What the prayer, dhikr and dua widgets show over time, read from the timeline as WidgetKit would read it: at
/// any moment the latest entry whose date has come.
struct PrayerTimelineTests {
    private static let hour: TimeInterval = 3600
    /// 2026-01-01 00:00 UTC.
    private static let origin = Date(timeIntervalSinceReferenceDate: 788_918_400)
    /// Hours from midnight to fajr, dhuhr, asr, maghrib and isha.
    private static let prayerHours: [Double] = [5, 12, 15, 17.5, 19]
    /// The second day has 23 hours, as on the night the clocks go forward: tomorrow is never 24 hours away.
    private static let dayHours: [Double] = [24, 23, 24, 24, 24]

    private static let days: [WidgetDay] = dayHours.indices.map { index in
        let start = origin.addingTimeInterval(dayHours[..<index].reduce(0, +) * hour)
        let prayers = prayerHours.enumerated().map { prayer, hours in
            WidgetDay.Prayer(name: "\(index).\(prayer)", time: "", date: start.addingTimeInterval(hours * hour))
        }
        return WidgetDay(start: start, city: "", prayers: prayers, dhikr: "", dua: "", display: nil)
    }

    private static func time(_ hours: Double) -> Date { origin.addingTimeInterval(hours * hour) }

    /// The day `time` falls in and the first prayer after it. A day whose end is not known yet shows nothing, so
    /// that the widget asks for the app rather than keep showing a day that is over.
    private static func expected(at time: Date) -> (day: WidgetDay?, next: WidgetDay.Prayer?) {
        guard let index = days.lastIndex(where: { $0.start <= time }), index + 1 < days.count else {
            return (nil, nil)
        }
        return (days[index], days.flatMap(\.prayers).first { $0.date > time })
    }

    /// Each prayer and midnight, a second either side of them, and every quarter of an hour in between.
    private static func moments(from start: Date, to end: Date) -> [Date] {
        let edges = days.flatMap { [$0.start] + $0.prayers.map(\.date) }.flatMap { [$0 - 1, $0, $0 + 1] }
        let grid = stride(from: start, through: end, by: hour / 4)
        return (edges + grid + [start, end]).filter { $0 >= start && $0 <= end }.sorted()
    }

    // Starts mid-morning, on isha itself, and after the last isha but one, when the timeline runs out of days.
    @Test("Each widget shows the day and the next prayer of the moment", arguments: [true, false], [10, 19, 68.5])
    func showsTheMoment(showPrayerTimes: Bool, nowHours: Double) throws {
        let now = Self.time(nowHours)
        let entries = PrayerTimeline(showPrayerTimes: showPrayerTimes).entries(days: Self.days, now: now)
        let dates = entries.map(\.date)
        #expect(dates == dates.sorted())
        let end = try #require(dates.last)
        for moment in Self.moments(from: now, to: end) {
            let entry = try #require(entries.last { $0.date <= moment }, "nothing shown at \(moment)")
            let expected = Self.expected(at: moment)
            #expect(entry.today == expected.day, "day at \(moment)")
            if showPrayerTimes {
                #expect(entry.next == expected.next, "next prayer at \(moment)")
            } else {
                // The dhikr and dua cards only show with a next prayer, though they do not display it.
                #expect((entry.next == nil) == (expected.day == nil), "next prayer at \(moment)")
            }
        }
    }

    @Test("Without the days around now, the widgets ask to open the app", arguments: [
        ([], 10),
        (days, -1),
        (days, 100)
    ] as [([WidgetDay], Double)])
    func missingSnapshot(days: [WidgetDay], nowHours: Double) {
        let now = Self.time(nowHours)
        let entries = PrayerTimeline(showPrayerTimes: true).entries(days: days, now: now)
        // A single entry also tells WidgetKit not to reload the timeline until the app writes new days.
        #expect(entries.count == 1)
        #expect(entries.first?.date == now)
        #expect(entries.first?.today == nil)
    }
}
