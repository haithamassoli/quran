import Foundation
import Testing

/// The widgets of the reading pick the day's plan and ayah themselves, days after the app wrote them.
struct ReadingCardsTests {
    private static let hour: TimeInterval = 3600
    /// 2026-01-01 00:00 UTC, the 20,454th day since 1970.
    private static let newYear = Date(timeIntervalSinceReferenceDate: 788_918_400)

    // The day is the device's: at the same moment it is still yesterday in New York and long since today in Amman.
    @Test("A day starts at the device's own midnight", arguments: [
        ("UTC", 0, 20_454), ("UTC", -1, 20_453),
        ("Asia/Amman", -3, 20_454), ("Asia/Amman", -3.01, 20_453),
        ("America/New_York", 4.99, 20_453), ("America/New_York", 5, 20_454)
    ])
    func dayNumber(zone: String, hours: Double, day: Int) throws {
        let zone = try #require(TimeZone(identifier: zone))
        #expect(LocalDay.number(of: Self.newYear.addingTimeInterval(hours * Self.hour), in: zone) == day)
    }

    // On the night the clocks go forward a day has 23 hours: each entry must still fall on a new day's first moment.
    // In Santiago they change at midnight, so that day starts at one, and the next ones at midnight again.
    @Test("A timeline has one entry per day over a change of the clocks", arguments: [
        ("Europe/Berlin", "2026-03-28T20:00:00Z", 20_540), ("America/Santiago", "2026-09-06T15:00:00Z", 20_702)
    ])
    func midnights(zone: String, now: String, day: Int) throws {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = try #require(TimeZone(identifier: zone))
        let now = try #require(ISO8601DateFormatter().date(from: now))
        let starts = LocalDay.starts(from: now, count: 3, calendar: calendar)
        #expect(starts.map { LocalDay.number(of: $0, in: calendar.timeZone) } == [day, day + 1, day + 2])
        #expect(starts.dropFirst().allSatisfy { calendar.startOfDay(for: $0) == $0 })
    }

    @Test("The cycle of ayahs starts over after its last one")
    func cycle() {
        let ayah = SavedAyah(text: "", reference: "", link: "")
        let saved = SavedAyahs(edition: 1, ayahs: Array(repeating: ayah, count: 60))
        #expect((20_454...20_460).map { saved.index(on: $0) } == [54, 55, 56, 57, 58, 59, 0])
        #expect(SavedAyahs(edition: 1, ayahs: []).index(on: 20_454) == nil)
    }

    @Test("A widget's link comes back from its URL whole", arguments: ["daily", "bookmark:12", "ayah:2:152"])
    func link(id: String) throws {
        let url = try #require(ReadingRoute.url(id))
        #expect(ReadingRoute.link(in: url) == id)
    }

    @Test("Another widget's URL carries no link of this kind")
    func otherLinks() throws {
        #expect(ReadingRoute.link(in: try #require(ReminderRoute.url)) == nil)
    }
}
