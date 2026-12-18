import Foundation
import Testing
import UserNotifications

struct ReminderAlertTests {
    private static func alert(
        date: Date = Date(timeIntervalSinceReferenceDate: 788_936_400),
        title: String = "الفجر",
        body: String = "حان الآن موعد أذان الفجر",
        sound: String = "makkah",
        delivery: ReminderDelivery = .notification
    ) -> ReminderAlert {
        ReminderAlert(identifier: "reminders.event.1", date: date, title: title, body: body, sound: sound,
                      delivery: delivery)
    }

    @Test("Reminders at the same minute each keep a notification, under keys that outlive earlier reminders")
    func simultaneousReminders() {
        let times: [Int64] = [1_000, 2_000, 2_000, 3_000]
        let identifiers = ReminderAlert.identifiers(at: times)
        #expect(Set(identifiers).count == times.count)
        #expect(identifiers.allSatisfy { $0.hasPrefix(ReminderAlert.prefix) })
        // Once the first one is over, the next refresh must find the others pending under the same keys.
        #expect(ReminderAlert.identifiers(at: Array(times.dropFirst())) == Array(identifiers.dropFirst()))
    }

    // iOS keeps 64 pending notifications an app; the app's other notifications (a preview) leave less room.
    @Test("Reminders fill the room the app's other pending notifications leave", arguments: [
        (0, 0, 60),
        (60, 0, 60),
        (40, 1, 59),
        (60, 4, 56),
        (0, 70, 0)
    ])
    func room(reminders: Int, others: Int, expected: Int) {
        let others = (0..<others).map { $0 == 0 ? "reminders.preview" : "other.\($0)" }
        let pending = (0..<reminders).map { ReminderAlert.prefix + "\($0).0" } + others
        #expect(ReminderAlert.room(within: 60, pending: pending) == expected)
    }

    // An unchanged reminder is left pending; one whose text, sound or interruption changed is scheduled again.
    @Test("A pending reminder is replaced when what the reader sees or hears changes", arguments: [
        (alert(), false),
        (alert(title: "الظهر"), true),
        (alert(body: "حان الآن موعد أذان الظهر"), true),
        (alert(sound: "silent"), true),
        (alert(delivery: .timeSensitive), true)
    ])
    func replacesChangedReminder(current: ReminderAlert, replaced: Bool) {
        #expect(current.matches(Self.alert().request) == !replaced)
    }

    // The app writes the reminders of the city's prayer times; a phone that travels must not move them.
    @Test("A reminder fires at its moment in whatever time zone the phone is later")
    func fixedMoment() throws {
        let saved = NSTimeZone.default
        defer { NSTimeZone.default = saved }
        let date = Date(timeIntervalSince1970: (Date.now.timeIntervalSince1970 / 60).rounded(.up) * 60 + 3 * 86_400)
        NSTimeZone.default = try #require(TimeZone(identifier: "Asia/Amman"))
        let request = Self.alert(date: date).request
        NSTimeZone.default = try #require(TimeZone(identifier: "Asia/Tokyo"))
        let trigger = try #require(request.trigger as? UNCalendarNotificationTrigger)
        #expect(trigger.nextTriggerDate() == date)
    }
}
