import Foundation
import UserNotifications

/// The buttons of the reminder of «وردي» and what its notification carries for them. Shared by the app, which answers
/// them, and the extension, which removes the day's reminder once the widget completes the portion. No Kotlin here:
/// the unit tests compile this file without the framework. The answers are the ids of `WirdAnswer`.
enum WirdActions {
    static let kind = "wird"
    /// The part of all the wirds but the surahs (`WirdTimes.kt`), which have reminders of their own.
    static let plans = "plans"
    private static let prefix = "wird:"

    private enum Key {
        static let kind = "kind"
        static let day = "wirdDay"
        static let undo = "undo"
        static let part = "wirdPart"
        /// An answered notification, put back in place without a sound: `willPresent` shows it in the list alone.
        static let quiet = "quiet"
    }

    /// One category per list of answers, so the buttons follow the event: «قرأت من مصحفي» and «إيقاف مؤقت», or the
    /// pause alone. None without answers.
    static func category(for answers: [String]) -> String {
        answers.isEmpty ? "" : prefix + answers.joined(separator: ",")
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

    /// What a notification is about: `part` of the wirds of `day`, its buttons, and what an «تراجع» among them takes
    /// back. No part for one an earlier version planned, which is about them all.
    struct Mark: Equatable, Sendable {
        let day: Int
        let part: String
        let answers: [String]
        var undo = ""
    }

    static func mark(_ content: UNMutableNotificationContent, _ mark: Mark) {
        content.userInfo[Key.kind] = kind
        content.userInfo[Key.day] = mark.day
        content.userInfo[Key.undo] = mark.undo
        content.userInfo[Key.part] = mark.part
        content.categoryIdentifier = category(for: mark.answers)
    }

    /// What a notification of the wird is about; nil for any other notification.
    static func mark(of content: UNNotificationContent) -> Mark? {
        let info = content.userInfo
        guard info[Key.kind] as? String == kind, let day = info[Key.day] as? Int else { return nil }
        return Mark(
            day: day,
            part: info[Key.part] as? String ?? "",
            answers: content.categoryIdentifier.dropFirst(prefix.count).split(separator: ",").map(String.init),
            undo: info[Key.undo] as? String ?? ""
        )
    }

    static func isQuiet(_ info: [AnyHashable: Any]) -> Bool { info[Key.quiet] as? Bool ?? false }

    /// What takes the place of an answered notification: no sound, nothing that lights the screen.
    static func reply(title: String, body: String, _ mark: Mark) -> UNMutableNotificationContent {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = nil
        content.interruptionLevel = .passive
        Self.mark(content, mark)
        content.userInfo[Key.quiet] = true
        return content
    }

    /// The pending reminders of `day` that ask for no surah, to drop once the rest is done.
    static func pending(on day: Int, among requests: [UNNotificationRequest]) -> [String] {
        requests.filter { request in
            guard let mark = mark(of: request.content), mark.day == day else { return false }
            return mark.part == plans || mark.part.isEmpty
        }.map(\.identifier)
    }
}
