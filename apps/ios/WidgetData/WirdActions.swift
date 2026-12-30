import Foundation
import UserNotifications

/// The buttons of the reminder of «وردي» and what its notification carries for them. Shared by the app, which answers
/// them, and the extension, which removes the day's reminder once the widget completes the portion. No Kotlin here:
/// the unit tests compile this file without the framework. The answers are the ids of `WirdAnswer`.
enum WirdActions {
    static let kind = "wird"
    /// The part of all the wirds but the surahs (`WirdAsk.kt`), which have reminders of their own.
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

        /// None for one about all the wirds.
        var parts: Set<String> { Set(part.split(separator: ",").map(String.init)) }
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

    /// The reminders of the day that have nothing left to ask, now that the wirds stand as `shown`. One can be about
    /// several parts at once; one an earlier version planned names none and is about them all.
    static func answered(
        on day: Int,
        by shown: WirdShown,
        among requests: [UNNotificationRequest]
    ) -> [UNNotificationRequest] {
        requests.filter { request in
            guard let mark = mark(of: request.content), mark.day == day else { return false }
            let parts = mark.parts.isEmpty ? Set(shown.rows.map(\.part)) : mark.parts
            return !parts.isEmpty && parts.allSatisfy(shown.answers)
        }
    }
}

private extension WirdShown {
    /// Whether `part` asks for nothing more. An open wird asks only for some reading, and only while no other of its
    /// part was done (`WirdAsk`).
    func answers(_ part: String) -> Bool {
        let rows = rows.filter { $0.part == part }
        guard !rows.contains(where: { $0.state == .due }) else { return false }
        let open = rows.filter { $0.state == .open }
        return rows.contains(where: \.isDone) || (!open.isEmpty && open.allSatisfy { $0.value > 0 })
    }
}

/// The reminders the widget removed because what they ask for was done, to put back should the reader take that back.
/// The app forgets them once it plans the reminders by other wishes or for another day (`settle`).
enum DroppedReminders {
    private static let key = "wird.dropped"
    private static let plan = "wird.dropped.plan"

    static func load(in defaults: UserDefaults = AppGroup.defaults) -> [UNNotificationRequest] {
        guard let data = defaults.data(forKey: key) else { return [] }
        let classes = [NSArray.self, UNNotificationRequest.self]
        let saved = try? NSKeyedUnarchiver.unarchivedObject(ofClasses: classes, from: data)
        return saved as? [UNNotificationRequest] ?? []
    }

    static func save(_ requests: [UNNotificationRequest], in defaults: UserDefaults = AppGroup.defaults) {
        guard !requests.isEmpty else { return forget(in: defaults) }
        // Without it a wird taken back has no reminder until the app plans it again.
        let data = try? NSKeyedArchiver.archivedData(withRootObject: requests, requiringSecureCoding: true)
        defaults.set(data, forKey: key)
    }

    /// As the app plans the reminders anew. What a widget dropped stays only while `plan` says that nothing else
    /// changed (`wishes` of the shared settings), its time has not passed, and none of `marks`, which are
    /// planned now, is about the same wirds.
    static func settle(plan: String, planned marks: [WirdActions.Mark], in defaults: UserDefaults = AppGroup.defaults) {
        let same = defaults.string(forKey: Self.plan) == plan
        defaults.set(plan, forKey: Self.plan)
        guard same else { return forget(in: defaults) }
        save(load(in: defaults).filter { request in
            guard let mark = WirdActions.mark(of: request.content), isComing(request) else { return false }
            return !marks.contains { $0.day == mark.day && !$0.parts.isDisjoint(with: mark.parts) }
        }, in: defaults)
    }

    private static func isComing(_ request: UNNotificationRequest) -> Bool {
        (request.trigger as? UNCalendarNotificationTrigger)?.nextTriggerDate() != nil
    }

    static func forget(in defaults: UserDefaults = AppGroup.defaults) { defaults.removeObject(forKey: key) }

    /// Those of `day` to put back, as the wirds stand as `shown`. One whose time has passed stays away.
    static func returning(
        on day: Int,
        with shown: WirdShown,
        among dropped: [UNNotificationRequest]
    ) -> [UNNotificationRequest] {
        let answered = WirdActions.answered(on: day, by: shown, among: dropped).map(\.identifier)
        let parts = Set(shown.rows.map(\.part))
        return dropped.filter { request in
            guard let mark = WirdActions.mark(of: request.content), mark.day == day else { return false }
            // One that is also about a wird the reader has given up since stays away.
            return !answered.contains(request.identifier) && isComing(request)
                && mark.parts.isSubset(of: parts)
        }
    }

    /// What there is to put back once the wirds of `day` are settled: `answered` now too, and not what `returned`.
    /// Those of another day stay until their time has passed: a press after midnight can be about the day before.
    static func kept(
        _ dropped: [UNNotificationRequest],
        on day: Int,
        returned: [UNNotificationRequest],
        answered: [UNNotificationRequest]
    ) -> [UNNotificationRequest] {
        let gone = Set((returned + answered).map(\.identifier))
        return dropped.filter { request in
            guard WirdActions.mark(of: request.content)?.day == day else { return isComing(request) }
            return !gone.contains(request.identifier)
        } + answered
    }

    /// `request` under a name that none of `pending` has: the app numbers those of one minute, and may have given the
    /// number of a dropped one to another since. The next plan of the app takes it for one of its own.
    static func named(_ request: UNNotificationRequest, among pending: [String]) -> UNNotificationRequest {
        guard pending.contains(request.identifier) else { return request }
        return UNNotificationRequest(
            identifier: request.identifier + ".back", content: request.content, trigger: request.trigger
        )
    }
}
