import Foundation
import Shared
import UserNotifications

/// Keep capacity for a preview and any other pending notifications. Generate beyond the busiest day so
/// a change late in the evening, or enabling only Friday reminders, still fills the rolling window.
struct ReminderPlan: Sendable {
    static let limit = 60
    /// One card for each prayer until the same time tomorrow. iOS may take fewer: it limits the cards of an app.
    static let activityLimit = 5
    let alerts: [ReminderAlert]
    let widgetData: Data?
    let prayers: [LivePrayer]

    static func make(enabled: Bool) async -> Self {
        await Task.detached(priority: .utility) {
            let now = Int64(Date.now.timeIntervalSince1970 * 1000)
            let events = enabled ? Reminders.shared.events(nowMillis: now, days: 40, limit: Int32(limit)) : []
            var counts = [Int64: Int]()
            let alerts = events.map { event in
                // Two reminders can fall on the same minute. Keep the keys stable as earlier events expire.
                let index = counts[event.atMillis, default: 0]
                counts[event.atMillis] = index + 1
                return ReminderAlert(
                    identifier: ReminderAlert.prefix + "\(event.atMillis).\(index)",
                    date: Date(milliseconds: event.atMillis),
                    title: event.title,
                    body: event.body,
                    sound: event.sound,
                    delivery: ReminderDelivery(sound: event.sound, kind: event.kind, overSilent: event.overSilent)
                )
            }
            return Self(alerts: alerts, widgetData: widgetSnapshot(now: now), prayers: livePrayers(now: now))
        }.value
    }

    private static func livePrayers(now: Int64) -> [LivePrayer] {
        let live = Reminders.shared.activities.prayers(nowMillis: now, count: Int32(activityLimit))
        return live.prayers.map {
            .init(name: $0.name, time: $0.time, city: live.city, date: Date(milliseconds: $0.atMillis))
        }
    }

    // Re-use the cache across foreground transitions, sound changes and permission dialogs. Only a
    // change in the displayed day (including a different city or prayer calculation) requires a reload.
    private static func widgetSnapshot(now: Int64) -> Data? {
        guard WidgetDay.file != nil,
              let today = Reminders.shared.days(nowMillis: now, count: 1).first,
              WidgetDay.load().first != WidgetDay(day: today) else { return nil }
        let days = Reminders.shared.days(nowMillis: now, count: 40).map(WidgetDay.init)
        return try? JSONEncoder().encode(days)
    }
}

private extension Date {
    init(milliseconds: Int64) {
        self.init(timeIntervalSince1970: Double(milliseconds) / 1000)
    }
}

private extension WidgetDay {
    init(day: ReminderDay) {
        self.init(
            start: Date(milliseconds: day.startMillis),
            city: day.city,
            prayers: day.prayers.map { Prayer(name: $0.name, time: $0.time, date: Date(milliseconds: $0.atMillis)) },
            dhikr: day.dhikr,
            dua: day.dua,
            display: day.liveWidget ? .countdown : .timetable
        )
    }
}

/// How far past a silenced phone a reminder goes. Only alarms are heard in silent mode. Time-sensitive
/// notifications pass through Focus and stay mute, so the settings promise no more than that for adhkar.
enum ReminderDelivery: Sendable {
    case notification, timeSensitive, alarm

    init(sound: String, kind: ReminderKind, overSilent: Bool) {
        self = switch kind {
        case .adhan where overSilent && sound != "silent": .alarm
        case .dhikr where overSilent: .timeSensitive
        default: .notification
        }
    }

    /// An alarm that cannot be scheduled falls back to an ordinary notification.
    var level: UNNotificationInterruptionLevel { self == .timeSensitive ? .timeSensitive : .active }
}

struct ReminderAlert: Sendable {
    static let prefix = "reminders.event."
    let identifier: String
    let date: Date
    let title: String
    let body: String
    let sound: String
    let delivery: ReminderDelivery

    func matches(_ request: UNNotificationRequest) -> Bool {
        request.identifier == identifier && request.content.title == title &&
            request.content.body == body && request.content.userInfo["sound"] as? String == sound &&
            request.content.interruptionLevel == delivery.level
    }

    var request: UNNotificationRequest {
        // Use UTC calendar components, so travel doesn't shift an alert away from the configured city's prayer.
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .gmt
        let fields: Set<Calendar.Component> = [.calendar, .timeZone, .year, .month, .day, .hour, .minute, .second]
        let components = calendar.dateComponents(fields, from: date)
        let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
        let content = Self.content(title: title, body: body, sound: sound, delivery: delivery)
        return UNNotificationRequest(identifier: identifier, content: content, trigger: trigger)
    }

    static func file(_ sound: String) -> String { sound + ".caf" }

    static func content(
        title: String,
        body: String,
        sound: String,
        delivery: ReminderDelivery
    ) -> UNMutableNotificationContent {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.userInfo = ["sound": sound]
        switch sound {
        case "silent": content.sound = nil
        case "default": content.sound = .default
        default: content.sound = UNNotificationSound(named: UNNotificationSoundName(file(sound)))
        }
        content.interruptionLevel = delivery.level
        return content
    }
}
