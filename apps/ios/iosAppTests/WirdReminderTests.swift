import Foundation
import Testing
import UserNotifications

/// The reminder of «وردي».
extension WirdWidgetTests {
    private static func alert(
        day: Int = sunday,
        answers: [String],
        part: String = "plans",
        at date: Date = Date(timeIntervalSinceReferenceDate: 788_936_400)
    ) -> ReminderAlert {
        ReminderAlert(
            identifier: "reminders.event.1.0", date: date,
            title: "حان وردك", body: "ربع ساعة من القراءة", sound: "default", delivery: .notification,
            link: "wird", wird: .init(day: day, part: part, answers: answers)
        )
    }

    private static let offers = [["wird.read", "wird.pause"], ["wird.pause"], ["wird.undo"], ["wird.week", "wird.undo"]]

    // The buttons are chosen by category: a reminder must find the one registered for its answers, in their order,
    // and answer in the background, from the Lock Screen.
    @Test("A notification of the wird gets the buttons of its answers, answered in the background", arguments: offers)
    func category(answers: [String]) throws {
        let categories = WirdActions.categories(Self.offers, titles: [:])
        let content = WirdActions.reply(title: "", body: "", .init(day: 1, part: "", answers: answers))
        let reminder = Self.alert(answers: answers).request.content
        for identifier in [reminder.categoryIdentifier, content.categoryIdentifier] {
            let category = try #require(categories.first { $0.identifier == identifier })
            #expect(category.actions.map(\.identifier) == answers)
            #expect(category.actions.allSatisfy { $0.options.isDisjoint(with: [.foreground, .authenticationRequired]) })
        }
    }

    // Once the mushaf part is read, the reminder of the day no longer offers «قرأت من مصحفي»; it is about a day,
    // which an answer after midnight still means.
    @Test("A pending reminder of the wird is replaced when its buttons, its day or its wirds change")
    func identity() {
        let pending = Self.alert(answers: ["wird.read", "wird.pause"]).request
        #expect(Self.alert(answers: ["wird.read", "wird.pause"]).matches(pending))
        #expect(!Self.alert(answers: ["wird.pause"]).matches(pending))
        #expect(!Self.alert(day: Self.sunday + 1, answers: ["wird.read", "wird.pause"]).matches(pending))
        #expect(!Self.alert(answers: ["wird.read", "wird.pause"], part: "plans,67").matches(pending))
    }

    // One notification can be about several wirds, and «الملك» is still to be read when the khatma is done.
    @Test("A reminder goes once all it is about is done, and only then", arguments: [
        ("plans", ["pages": 4], true), ("plans", ["pages": 3], false), ("67", ["pages": 4], false),
        ("plans,67", ["pages": 4], false), ("plans,67", ["pages": 4, "surah.67": 1], true),
        ("", ["pages": 4], false), ("", ["pages": 4, "surah.67": 1], true)
    ])
    func answered(part: String, counts: [String: Int], gone: Bool) {
        let shown = Self.day(rows: [Self.khatma(), Self.surah()]).shown(counts: counts)
        let pending = Self.alert(answers: ["wird.read"], part: part).request
        #expect(WirdActions.answered(on: Self.sunday, by: shown, among: [pending]).isEmpty == !gone)
        #expect(WirdActions.answered(on: Self.sunday + 1, by: shown, among: [pending]).isEmpty)
    }

    @MainActor
    @Test("A reminder the widget removed comes back as it was when that is taken back, unless its time has passed")
    func returning() throws {
        try withDefaults { defaults in
            let day = Self.day(rows: [Self.khatma()])
            let coming = Self.alert(answers: ["wird.read", "wird.pause"], at: .now + 3600)
            let past = Self.alert(answers: ["wird.read"], at: .now - 3600)
            DroppedReminders.save([coming.request, past.request], in: defaults)
            let dropped = DroppedReminders.load(in: defaults)
            func returning(_ counts: [String: Int]) -> [UNNotificationRequest] {
                DroppedReminders.returning(on: Self.sunday, with: day.shown(counts: counts), among: dropped)
            }
            #expect(returning(["pages": 4]).isEmpty)
            let back = try #require(returning(["pages": 4, "pages.back": 1]).first)
            #expect(returning(["pages": 4, "pages.back": 1]).count == 1)
            #expect(coming.matches(back))
            let surah = Self.day(rows: [Self.surah()]).shown(counts: [:])
            #expect(DroppedReminders.returning(on: Self.sunday, with: surah, among: dropped).isEmpty)
            // The khatma was given up since, or the surah it shared a reminder with.
            let both = Self.alert(answers: ["wird.read"], part: "plans,67", at: .now + 3600).request
            let shown = day.shown(counts: ["pages": 3])
            #expect(DroppedReminders.returning(on: Self.sunday, with: shown, among: [both]).isEmpty)
        }
    }

    // Yesterday's surah is marked on one widget after today's reading was finished on another.
    @Test("A press for the day before keeps what was removed today, to be put back")
    func otherDays() {
        let monday = Self.sunday + 1
        let today = Self.alert(day: monday, answers: ["wird.read"], at: .now + 3600).request
        let past = Self.alert(answers: ["wird.read"], at: .now - 3600).request
        #expect(DroppedReminders.kept([today], on: Self.sunday, returned: [], answered: []) == [today])
        #expect(DroppedReminders.kept([past, today], on: monday, returned: [today], answered: []).isEmpty)
        #expect(DroppedReminders.kept([], on: monday, returned: [], answered: [today]) == [today])
    }

    @Test("An open wird without any reading still asks, whatever was read of another")
    func openWirds() {
        let open = { (id: String, value: Int) in Self.row(id, state: "open", value: value, target: 0) }
        let pending = Self.alert(answers: ["wird.read"]).request
        func gone(_ rows: [SavedWirdRow]) -> Bool {
            let shown = Self.day(rows: rows).shown(counts: [:])
            return !WirdActions.answered(on: Self.sunday, by: shown, among: [pending]).isEmpty
        }
        #expect(!gone([open("reading", 5), open("tafsir", 0)]))
        #expect(gone([open("reading", 5), open("tafsir", 5)]))
    }

    // The app runs between the press that finished a wird and the one that takes it back.
    @MainActor
    @Test("What the widget dropped outlives a plan of the same wishes, and no other")
    func settles() throws {
        try withDefaults { defaults in
            let coming = Self.alert(answers: ["wird.read"], at: .now + 3600)
            func left(after plan: String, planned marks: [WirdActions.Mark] = []) -> Int {
                DroppedReminders.settle(plan: "a", planned: [], in: defaults)
                DroppedReminders.save([coming.request], in: defaults)
                DroppedReminders.settle(plan: plan, planned: marks, in: defaults)
                return DroppedReminders.load(in: defaults).count
            }
            #expect(left(after: "a") == 1)
            #expect(left(after: "b") == 0)
            #expect(left(after: "a", planned: [.init(day: Self.sunday, part: "plans,67", answers: [])]) == 0)
            #expect(left(after: "a", planned: [.init(day: Self.sunday + 1, part: "plans", answers: [])]) == 1)
            // Its number went to another reminder of the same minute.
            let named = DroppedReminders.named(coming.request, among: [coming.identifier])
            #expect(named.identifier != coming.identifier)
            #expect(named.identifier.hasPrefix(ReminderAlert.prefix))
        }
    }

    // The reply takes the place of the answered notification: it must not ring again, and its «تراجع» must carry back
    // what it undoes, for the day it was about.
    @Test("The reply to an answer is silent and carries its day and what «تراجع» takes back")
    func reply() {
        let mark = WirdActions.Mark(day: Self.sunday, part: "18", answers: ["wird.undo"], undo: "{}")
        let content = WirdActions.reply(title: "سُجّل ورد اليوم", body: "تقبّل الله منك.", mark)
        #expect(content.sound == nil)
        #expect(content.interruptionLevel == .passive)
        #expect(WirdActions.isQuiet(content.userInfo))
        #expect(WirdActions.mark(of: content) == mark)
        #expect(!WirdActions.isQuiet(Self.alert(answers: ["wird.pause"]).request.content.userInfo))
    }
}
