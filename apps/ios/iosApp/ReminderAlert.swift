import Foundation
import UserNotifications

// The notifications themselves, apart from the shared planner that dates them (ReminderPlan.swift). Nothing here
// touches the Kotlin framework, so the unit tests (apps/ios/iosAppTests) compile this file without the app.

/// How far past a silenced phone a reminder goes. Only alarms are heard in silent mode. Time-sensitive
/// notifications pass through Focus and stay mute, so the settings promise no more than that for adhkar.
enum ReminderDelivery: Sendable {
    case notification, timeSensitive, alarm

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
    /// The app link a tap opens instead of the reminder settings.
    var link: String?
    /// The day a reminder of «وردي» is about and the answers of its buttons (`WirdActions`).
    var wird: (day: Int, answers: [String])?

    /// Two reminders can fall on the same minute: numbering them per time gives each its own pending notification.
    /// Keep the keys stable as earlier events expire, so a refresh leaves the notifications still due in place.
    static func identifiers(at times: [Int64]) -> [String] {
        var counts = [Int64: Int]()
        return times.map { time in
            let index = counts[time, default: 0]
            counts[time] = index + 1
            return prefix + "\(time).\(index)"
        }
    }

    /// How many reminders fit beside the app's other pending notifications (a preview, say) within `limit`. The
    /// reminders already pending do not count: each pass replaces them.
    static func room(within limit: Int, pending identifiers: [String]) -> Int {
        max(0, limit - identifiers.filter { !$0.hasPrefix(prefix) }.count)
    }

    func matches(_ request: UNNotificationRequest) -> Bool {
        request.identifier == identifier && request.content.title == title &&
            request.content.body == body && request.content.userInfo["sound"] as? String == sound &&
            request.content.interruptionLevel == delivery.level &&
            // A day whose buttons changed (the mushaf part was read) gets them changed.
            request.content.categoryIdentifier == WirdActions.category(for: wird?.answers ?? []) &&
            WirdActions.day(of: request.content.userInfo) == wird?.day
    }

    var request: UNNotificationRequest {
        // Use UTC calendar components, so travel doesn't shift an alert away from the configured city's prayer.
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .gmt
        let fields: Set<Calendar.Component> = [.calendar, .timeZone, .year, .month, .day, .hour, .minute, .second]
        let components = calendar.dateComponents(fields, from: date)
        let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
        let content = Self.content(title: title, body: body, sound: sound, delivery: delivery)
        if let link { content.userInfo["link"] = link }
        if let wird { WirdActions.mark(content, day: wird.day, answers: wird.answers) }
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
