import Foundation
import Testing

/// The widgets read the file the app wrote, possibly by the version before an update, until the app runs again.
struct WidgetScheduleTests {
    /// One day as `JSONEncoder()` in ReminderPlan writes it: dates are seconds since 2001-01-01 (2026-01-01 here).
    private static func snapshot(display: String?) -> Data {
        let display = display.map { #", "display": "\#($0)""# } ?? ""
        return Data(#"""
        [{"start": 788918400, "city": "Amman", "dhikr": "…", "dua": "…"\#(display),
          "prayers": [{"name": "Fajr", "time": "5:00", "date": 788936400}]}]
        """#.utf8)
    }

    // A nil `display` is a file from before the choice existed; those widgets showed the countdown.
    @Test("A snapshot the app wrote shows its days", arguments: [
        ("countdown", .countdown),
        ("timetable", .timetable),
        (nil, nil)
    ] as [(String?, WidgetDay.Display?)])
    func readsSnapshot(written: String?, display: WidgetDay.Display?) throws {
        let day = try #require(WidgetDay.decode(Self.snapshot(display: written)).first)
        let start = try #require(ISO8601DateFormatter().date(from: "2026-01-01T00:00:00Z"))
        #expect(day.start == start)
        #expect(day.city == "Amman")
        #expect(day.prayers.map(\.date) == [start.addingTimeInterval(5 * 3600)])
        #expect(day.display == display)
    }

    // No days makes the widgets ask the reader to open the app, which writes a file this version can read.
    @Test("A file the widgets cannot read gives no days instead of failing", arguments: [
        Data(),
        Data("[{".utf8),
        Data(#"[{"start":788918400,"city":"Amman"}]"#.utf8)
    ])
    func unreadableSnapshot(data: Data) {
        #expect(WidgetDay.decode(data).isEmpty)
    }
}
