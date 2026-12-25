import Foundation
import UserNotifications

/// The buttons of the reminder of «وردي» and what its notification carries for them. Shared by the app, which answers
/// them, and the extension, which removes the day's reminder once the widget completes the portion. No Kotlin here:
/// the unit tests compile this file without the framework. The answers are the ids of `WirdAnswer`.
enum WirdActions {
    static let kind = "wird"

    private enum Key {
        static let kind = "kind"
        static let day = "wirdDay"
        static let undo = "undo"
        /// An answered notification, put back in place without a sound: `willPresent` shows it in the list alone.
        static let quiet = "quiet"
    }

    /// One category per list of answers, so the buttons follow the event: «قرأت من مصحفي» and «إيقاف مؤقت», or the
    /// pause alone. None without answers.
    static func category(for answers: [String]) -> String {
        answers.isEmpty ? "" : "wird:" + answers.joined(separator: ",")
    }

    /// The categories for every list of answers a notification of the wird can offer, `titles` by answer.
    static func categories(_ offers: [[String]], titles: [String: String]) -> Set<UNNotificationCategory> {
        Set(offers.map { answers in
            let actions = answers.map {
                // Neither `.foreground` nor `.authenticationRequired`: the answer is written down from the Lock
                // Screen, without opening the app.
                UNNotificationAction(identifier: $0, title: titles[$0] ?? $0, options: [])
            }
            return UNNotificationCategory(
                identifier: category(for: answers), actions: actions, intentIdentifiers: [], options: []
            )
        })
    }

    /// Marks `content` as the wird's of `day`, with its buttons and what an «تراجع» among them takes back.
    static func mark(_ content: UNMutableNotificationContent, day: Int, answers: [String], undo: String = "") {
        content.userInfo[Key.kind] = kind
        content.userInfo[Key.day] = day
        content.userInfo[Key.undo] = undo
        content.categoryIdentifier = category(for: answers)
    }

    /// The day a notification of the wird is about; nil for any other notification.
    static func day(of info: [AnyHashable: Any]) -> Int? {
        guard info[Key.kind] as? String == kind else { return nil }
        return info[Key.day] as? Int
    }

    static func undo(of info: [AnyHashable: Any]) -> String? {
        (info[Key.undo] as? String).flatMap { $0.isEmpty ? nil : $0 }
    }

    static func isQuiet(_ info: [AnyHashable: Any]) -> Bool { info[Key.quiet] as? Bool ?? false }

    /// What takes the place of an answered notification: no sound, nothing that lights the screen.
    static func reply(
        title: String,
        body: String,
        answers: [String],
        day: Int,
        undo: String
    ) -> UNMutableNotificationContent {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = nil
        content.interruptionLevel = .passive
        mark(content, day: day, answers: answers, undo: undo)
        content.userInfo[Key.quiet] = true
        return content
    }

    /// The pending reminders of the wird of `day`, to drop once it is done.
    static func pending(on day: Int, among requests: [UNNotificationRequest]) -> [String] {
        requests.filter { Self.day(of: $0.content.userInfo) == day }.map(\.identifier)
    }
}
