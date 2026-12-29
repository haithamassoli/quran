import Foundation
import Testing
import UserNotifications

/// The widget «وردي» counts its own taps until the app takes them in, and the reminder of the wird answers from its
/// buttons. Both run without the Kotlin framework.
struct WirdWidgetTests {
    /// A Sunday: 2026-12-20, as in `WirdCenterTest`.
    private static let sunday = 20_807

    private static func day(_ day: Int = sunday, value: Int, tapped: Int, state: String = "part") -> SavedWirdDay {
        SavedWirdDay(
            day: day, state: state, value: value, target: 15, detail: "من ١٥ دقيقة", done: "أتممت وردك",
            tap: "minutes", step: 5, tapped: tapped, alone: true
        )
    }

    // `value` already holds the taps the app took in: counting them again would finish a wird half read.
    @Test("A day shows the taps the record does not have yet, once", arguments: [
        (day(value: 5, tapped: 0), 0, 5, WirdShown.Mark.part(1.0 / 3)),
        (day(value: 5, tapped: 0), 5, 10, .part(2.0 / 3)),
        (day(value: 10, tapped: 5), 5, 10, .part(2.0 / 3)),
        (day(value: 10, tapped: 5), 10, 15, .done),
        // The record knows of more than the counter (a tap counted on another phone): never less than it says.
        (day(value: 10, tapped: 10), 5, 10, .part(2.0 / 3)),
        (day(value: 0, tapped: 0, state: "rest"), 0, 0, .off)
    ])
    func pendingTaps(day: SavedWirdDay, counted: Int, value: Int, mark: WirdShown.Mark) {
        let shown = day.shown(counted: counted)
        #expect(shown.value == value)
        #expect(shown.mark == mark)
        #expect(shown.text == (mark == .done ? "أتممت وردك" : day.detail))
    }

    // Taps on a surah would be counted for nothing the app takes in.
    @Test("A surah has no +, and the other wirds have one")
    func adds() {
        let surah = SavedWirdDay(
            day: Self.sunday, state: "due", value: 3, target: 12, detail: "سورة الكهف", done: "أتممت وردك",
            tap: "surah", step: 0, tapped: 0, alone: true
        )
        #expect(!surah.shown(counted: 0).adds)
        #expect(Self.day(value: 5, tapped: 0).shown(counted: 0).adds)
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
        let days = (first...first + 3).map { Self.day($0, value: 0, tapped: 0, state: "due") }
        let (today, week) = try #require(WirdStore.week(of: first + 2, in: days))
        #expect(today.day == first + 2)
        let written: [Int?] = [nil, first, first + 1, first + 2, first + 3, nil, nil]
        #expect(week.map { $0?.day } == written)
        // Days the app wrote are over: the widget asks for the app rather than showing another day.
        #expect(WirdStore.week(of: first + 4, in: days) == nil)
    }

    // The app reads the counts back and never resets them; only the extension, the one writer, drops old ones.
    @MainActor
    @Test("The counts of the + add up per day and kind, and those the app no longer reads are dropped")
    func counts() throws {
        let suite = "wird.tests.\(UUID().uuidString)"
        let defaults = try #require(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        WirdTaps.add(5, of: "minutes", on: Self.sunday - 7, in: defaults)
        WirdTaps.add(5, of: "minutes", on: Self.sunday - 6, in: defaults)
        WirdTaps.add(1, of: "pages", on: Self.sunday, in: defaults)
        WirdTaps.add(1, of: "pages", on: Self.sunday, in: defaults)
        let recent = WirdTaps.recent(today: Self.sunday, in: defaults)
        #expect(recent.map(\.day) == [Self.sunday - 6, Self.sunday])
        #expect(recent.last?.counts == ["pages": 2, "minutes": 0, "tafsir": 0])
        #expect(defaults.object(forKey: WirdTaps.key(day: Self.sunday - 7, tap: "minutes")) == nil)
    }

    private static func alert(day: Int = sunday, answers: [String], part: String = "plans") -> ReminderAlert {
        ReminderAlert(
            identifier: "reminders.event.1.0", date: Date(timeIntervalSinceReferenceDate: 788_936_400),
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
        #expect(WirdActions.pending(on: Self.sunday, among: [pending]) == [pending.identifier])
        #expect(WirdActions.pending(on: Self.sunday + 1, among: [pending]).isEmpty)
        // «الملك» is still to be read when the khatma is done.
        let surahs = ["67", "plans,67"].map { Self.alert(answers: ["wird.read"], part: $0).request }
        #expect(WirdActions.pending(on: Self.sunday, among: surahs).isEmpty)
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
