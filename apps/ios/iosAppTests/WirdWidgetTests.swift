import Foundation
import Testing
import UserNotifications

/// The widget «وردي» counts its own presses until the app takes them in, and the reminder of the wird answers from its
/// buttons. Both run without the Kotlin framework.
struct WirdWidgetTests {
    /// A Sunday: 2026-12-20, as in `WirdCenterTest`.
    private static let sunday = 20_807

    /// A wird of the day as the app writes it: 15 minutes of reading, unless the test says otherwise.
    private static func row(
        _ id: String = "reading",
        state: String = "due",
        value: Int = 0,
        target: Int = 15,
        pages: ClosedRange<Int>? = nil,
        tap: String = "minutes",
        step: Int = 5,
        tapped: Int = 0,
        tappedBack: Int = 0,
        byHand: Int = 0,
        seconds: Int = 0,
        pageSeconds: Int = 0,
        seen: Int = 0,
        part: String = "plans",
        since: Int = 0
    ) -> SavedWirdRow {
        SavedWirdRow(
            id: id, name: id, state: state, value: value, target: target, first: pages?.lowerBound ?? 0,
            last: pages?.upperBound ?? 0, whole: "كله", detail: "من \(target)", finished: "تم", tap: tap, step: step,
            tapped: tapped, tappedBack: tappedBack, byHand: byHand, seconds: seconds, pageSeconds: pageSeconds,
            seen: seen, part: part, since: since
        )
    }

    /// Of three pages, `seen` of them read in the app.
    private static func surah(seen: Int = 0, tapped: Int = 0, byHand: Int = 0) -> SavedWirdRow {
        let isDone = byHand > 0 || seen == 3
        return row(
            "surah:67", state: isDone ? "done" : "due", value: isDone ? 3 : seen, target: 3, tap: "surah.67", step: 1,
            tapped: tapped, byHand: byHand, seen: seen, part: "67"
        )
    }

    private static func khatma(
        value: Int = 0, tapped: Int = 0, tappedBack: Int = 0, byHand: Int = 0, since: Int = 0
    ) -> SavedWirdRow {
        row(
            "khatma", value: value, target: 4, pages: (10 + value)...13, tap: "pages", step: 1,
            tapped: tapped, tappedBack: tappedBack, byHand: byHand, since: since
        )
    }

    private static func day(_ day: Int = sunday, state: String = "due", rows: [SavedWirdRow]) -> SavedWirdDay {
        SavedWirdDay(
            day: day, state: state, done: 0, asked: rows.count, share: 0, finished: "أتممت وردك", note: "يوم راحة",
            rows: rows
        )
    }

    /// A wird, what the widget counted, and what it should show then.
    struct Pending: Sendable {
        let row: SavedWirdRow
        let counts: [String: Int]
        let value: Int
        let byHand: Int
    }

    // `value` already holds the presses the app took in: counting them again would finish a wird half read.
    @Test("A wird shows the presses the record does not have yet, once", arguments: [
        Pending(row: row(value: 5, byHand: 5), counts: [:], value: 5, byHand: 5),
        Pending(row: row(value: 5), counts: ["minutes": 5], value: 10, byHand: 5),
        Pending(row: row(value: 10, tapped: 5, byHand: 5), counts: ["minutes": 5], value: 10, byHand: 5),
        Pending(row: row(value: 10, tapped: 5, byHand: 5), counts: ["minutes": 10], value: 15, byHand: 10),
        // Taken back since.
        Pending(
            row: row(value: 10, tapped: 10, byHand: 10), counts: ["minutes": 10, "minutes.back": 5], value: 5, byHand: 5
        ),
        // The counter began again, as after a backup of another phone was restored: never less than the record says.
        Pending(row: row(value: 10, tapped: 10, byHand: 10), counts: ["minutes": 5], value: 10, byHand: 10)
    ])
    func pending(test: Pending) {
        let shown = Self.day(rows: [test.row]).shown(counts: test.counts)
        #expect(shown.rows.map(\.value) == [test.value])
        #expect(shown.rows.map(\.byHand) == [test.byHand])
        #expect(shown.mark == (test.value == 15 ? .done : .part(Double(test.value) / 15)))
    }

    // A page is of the khatma and of the reading at once, and of a reading in minutes at the reader's own pace.
    @Test("A page counts for the khatma, moves its pages on, and adds its time to the reading")
    func pages() {
        let reading = Self.row(value: 4, seconds: 280, pageSeconds: 100)
        let shown = Self.day(rows: [Self.khatma(value: 1), reading]).shown(counts: ["pages": 2])
        #expect(shown.rows.map(\.value) == [3, 8])
        #expect(shown.rows.first?.pages == 13...13)
        #expect(shown.rows.last?.byHand == 0)
        let inPages = Self.row(target: 5, tap: "pages", step: 1)
        #expect(Self.day(rows: [Self.khatma(), inPages]).shown(counts: ["pages": 4]).rows.map(\.value) == [4, 4])
        // Its days to come were planned from the page it stands on today.
        let tomorrow = Self.day(Self.sunday + 1, rows: [Self.khatma()])
        let counts = [Self.sunday: ["pages": 3]]
        let earlier = WirdStore.pagesBefore(
            Self.sunday + 1, in: [Self.day(rows: [Self.khatma(tapped: 1)]), tomorrow], counts: counts
        )
        #expect(tomorrow.shown(counts: [:], earlier: earlier).rows.first?.pages == 12...15)
        // Pages pressed before the khatma began are none of its own.
        let begun = Self.day(Self.sunday + 1, rows: [Self.khatma(since: Self.sunday + 1)])
        #expect(WirdStore.pagesBefore(Self.sunday + 1, in: [Self.day(rows: [inPages]), begun], counts: counts) == 0)
    }

    @Test("Of the pages taken back, the khatma gives up only those that were added to it")
    func khatmaBack() {
        let khatma = Self.khatma(value: 2, tapped: 3, byHand: 1)
        let reading = Self.row(value: 4, target: 5, tap: "pages", step: 1, tapped: 3, byHand: 3)
        let shown = Self.day(rows: [khatma, reading]).shown(counts: ["pages": 3, "pages.back": 3])
        #expect(shown.rows.map(\.value) == [1, 1])
        let days = [Self.day(rows: [khatma, reading]), Self.day(Self.sunday + 1, rows: [Self.khatma()])]
        let counts = [Self.sunday: ["pages": 3, "pages.back": 3]]
        #expect(WirdStore.pagesBefore(Self.sunday + 1, in: days, counts: counts) == -1)
    }

    // The record tells a mark from one taken back by the count alone, and only one that grew is news to it.
    @Test("The count of a surah grows to the next odd one for a mark, to the next even one to undo it", arguments: [
        (surah(), 0, false, 1, true),
        (surah(), 2, false, 3, true),
        (surah(tapped: 2), 0, false, 3, true),
        (surah(tapped: 1, byHand: 1), 1, true, 2, false),
        // Marked in the app.
        (surah(byHand: 1), 0, true, 2, false),
        // A second press before the widget was drawn again.
        (surah(), 1, false, 1, true),
        // Read in the app, it is no mark that could be taken back.
        (surah(seen: 3), 0, true, 0, true),
        // Marked and then read in the app: without the mark it is read all the same.
        (surah(seen: 3, byHand: 1), 0, true, 2, true)
    ])
    @MainActor
    func surahs(row: SavedWirdRow, count: Int, back: Bool, next: Int, done: Bool) throws {
        try withDefaults { defaults in
            defaults.set(count, forKey: WirdTaps.key(day: Self.sunday, tap: row.tap))
            #expect(WirdTaps.press(row, back: back, on: Self.sunday, in: defaults) == (next != count))
            let counts = WirdTaps.all(in: defaults)[Self.sunday] ?? [:]
            #expect(counts["surah.67"] ?? 0 == next)
            #expect(Self.day(rows: [row]).shown(counts: counts).isDone == done)
        }
    }

    @MainActor
    @Test("A − takes back what was added by hand, here or in the app, and never more")
    func takesBack() throws {
        try withDefaults { defaults in
            let row = Self.row(value: 12, byHand: 3)
            @MainActor
            func press(back: Bool) -> Bool { WirdTaps.press(row, back: back, on: Self.sunday, in: defaults) }
            #expect(press(back: false))
            #expect(press(back: true))
            #expect(press(back: true))
            #expect(!press(back: true))
            #expect(WirdTaps.all(in: defaults) == [Self.sunday: ["minutes": 5, "minutes.back": 8]])
        }
    }

    // The record knows counts that this phone never made, and takes in nothing that is not beyond them.
    @MainActor
    @Test("After a backup was restored, each count goes on from what the record has")
    func restored() throws {
        try withDefaults { defaults in
            let row = Self.khatma(value: 1, tapped: 3, tappedBack: 2, byHand: 1)
            #expect(WirdTaps.press(row, back: false, on: Self.sunday, in: defaults))
            #expect(WirdTaps.press(row, back: true, on: Self.sunday, in: defaults))
            #expect(WirdTaps.press(row, back: true, on: Self.sunday, in: defaults))
            let counts = WirdTaps.all(in: defaults)[Self.sunday] ?? [:]
            #expect(counts == ["pages": 4, "pages.back": 4])
            #expect(Self.day(rows: [row]).shown(counts: counts).rows.map(\.value) == [0])
        }
    }

    // A button that moved under the finger would count the second of two quick presses for another wird.
    @Test("What is still to read comes first, but not in the moment after a press")
    func order() throws {
        let day = Self.day(rows: [Self.khatma(), Self.row(), Self.surah(seen: 3)])
        let counts = ["pages": 4]
        #expect(day.shown(counts: counts).rows.map(\.id) == ["reading", "khatma", "surah:67"])
        #expect(day.shown(counts: counts).next?.id == "reading")
        let held = day.shown(counts: counts, order: ["khatma", "reading", "surah:67"])
        #expect(held.rows.map(\.id) == ["khatma", "reading", "surah:67"])
        #expect(held.done == 2)
    }

    @Test("A day off shows what waits, a paused one what it stopped, and neither asks for anything")
    func dayOff() {
        let rest = Self.day(state: "rest", rows: [Self.row("surah:18", state: "rest", target: 0, tap: "", step: 0)])
        let paused = Self.day(state: "paused", rows: [Self.row(state: "paused")])
        #expect(rest.shown(counts: [:]).note == "يوم راحة")
        #expect(rest.shown(counts: [:]).waiting.map(\.id) == ["surah:18"])
        for shown in [rest, paused].map({ $0.shown(counts: [:]) }) {
            #expect(shown.mark == .off)
            let pressable = (shown.rows + shown.waiting).filter(\.counts)
            #expect(pressable.isEmpty)
        }
        #expect(paused.shown(counts: [:]).note != nil)
    }

    // The app writes the new file only once it runs: until then an update must not empty the widget.
    @Test("The file of the version before shows its one wird, and goes on counting for it")
    func oldFile() throws {
        let old = """
            [{"day":20806,"state":"missed","value":0,"target":15,"detail":"من ١٥ دقيقة","done":"أتممت وردك",
              "tap":"minutes","step":5,"tapped":0,"alone":true},
             {"day":20807,"state":"due","value":10,"target":15,"detail":"من ١٥ دقيقة","done":"أتممت وردك",
              "tap":"minutes","step":5,"tapped":5,"alone":true}]
            """
        let days = try JSONDecoder().decode([SavedWirdDay].self, from: Data(old.utf8))
        let today = try #require(days.last)
        #expect(today.shown(counts: ["minutes": 5]).rows.map(\.line) == ["١٠ من ١٥ دقيقة"])
        let shown = today.shown(counts: ["minutes": 10])
        #expect(shown.isDone)
        #expect(shown.rows.first?.counts == true)
        #expect(days.first?.shown(counts: [:]).mark == .due)
        let saved = [Self.day(rows: [Self.khatma(), Self.surah()])]
        #expect(try JSONDecoder().decode([SavedWirdDay].self, from: JSONEncoder().encode(saved)) == saved)
    }

    // The week of the app's screen starts on Saturday; the widget works it out itself on the midnights to come.
    @Test("The week of a day starts on the Saturday on or before it", arguments: [
        (sunday - 1, sunday - 1), (sunday, sunday - 1), (sunday + 5, sunday - 1), (sunday + 6, sunday + 6),
        (0, -5), (-1, -5)
    ])
    func weekStart(day: Int, saturday: Int) {
        #expect(WirdStore.weekStart(day) == saturday)
    }

    @Test("The widget picks today among the days written, and a dash for the days of its week not written")
    func picksTheDay() throws {
        let first = Self.sunday
        let days = (first...first + 3).map { Self.day($0, rows: [Self.row()]) }
        let (today, week) = try #require(WirdStore.week(of: first + 2, in: days))
        #expect(today.day == first + 2)
        let written: [Int?] = [nil, first, first + 1, first + 2, first + 3, nil, nil]
        #expect(week.map { $0?.day } == written)
        // Days the app wrote are over: the widget asks for the app rather than showing another day.
        #expect(WirdStore.week(of: first + 4, in: days) == nil)
    }

    @MainActor
    private func withDefaults(_ body: @MainActor (UserDefaults) throws -> Void) throws {
        let suite = "wird.tests.\(UUID().uuidString)"
        let defaults = try #require(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        try body(defaults)
    }

    // The widget goes on for 40 days without the app, which then takes in every one of them.
    @MainActor
    @Test("The presses of all the days the widget knew are kept until the app reads them")
    func counts() throws {
        try withDefaults { defaults in
            let khatma = Self.khatma()
            for day in [Self.sunday - 41, Self.sunday - 40, Self.sunday, Self.sunday] {
                #expect(WirdTaps.press(khatma, back: false, on: day, in: defaults))
            }
            #expect(WirdTaps.press(Self.surah(), back: false, on: Self.sunday, in: defaults))
            defaults.set(1, forKey: WirdTaps.key(day: Self.sunday + 1, tap: "pages"))
            // The day after belongs to a reader who flew west: the record would count it as today, and then again.
            let recent = WirdTaps.recent(today: Self.sunday, in: defaults)
            #expect(recent.map(\.day) == [Self.sunday - 40, Self.sunday])
            #expect(recent.last?.counts == ["pages": 2, "surah.67": 1])
        }
    }
}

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
