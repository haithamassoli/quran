import Foundation
import Testing

/// The widget «وردي» after midnight, on days the app wrote before it knew what was pressed until then.
extension WirdWidgetTests {
    // The days to come were written as if nothing were read before them: only the widget knows that it was.
    @Test("The last day of a khatma asks for the pages left, and the day after it for none")
    func khatmaEnds() throws {
        let khatma = Self.row(
            "khatma", target: 4, pages: 1...4, tap: "pages", step: 1, left: 10, end: 10
        )
        let tomorrow = Self.day(Self.sunday + 1, rows: [khatma])
        let days = [Self.day(rows: [khatma]), tomorrow]
        func shown(_ pressed: Int, since: Int = 0) -> WirdShown {
            tomorrow.shown(in: days, counts: [Self.sunday: ["pages": pressed], Self.sunday + 1: ["pages": since]])
        }
        #expect(shown(6).rows.first?.pages == 7...10)
        #expect(shown(6).rows.first?.target == 4)
        let last = try #require(shown(8).rows.first)
        #expect(last.pages == 9...10)
        #expect(last.target == 2)
        #expect(last.value == 0)
        #expect(last.rest == "صفحتان")
        #expect(shown(8, since: 1).rows.first?.pages == 10...10)
        #expect(shown(8, since: 1).rows.first?.rest == "من صفحتين")
        #expect(shown(8, since: 2).isDone)
        #expect(shown(10).rows.isEmpty)
        #expect(shown(10).mark == .off)
        // The other wirds of the day are asked for as before.
        let both = Self.day(Self.sunday + 1, rows: [khatma, Self.row()]).shown(counts: [:], earlier: 10)
        #expect(both.rows.map(\.id) == ["reading"])
        #expect(both.mark == .due)
        let open = Self.day(Self.sunday + 1, rows: [khatma, Self.row(state: "open", target: 0)])
        #expect(open.shown(counts: [:], earlier: 10).mark == .due)
        #expect(open.shown(counts: ["minutes": 5], earlier: 10).mark == .done)
    }

    // Sunday's «الملك» is still on the Home Screen when it is pressed on Monday, as in `WirdCenterTest`.
    @Test("A surah pressed after midnight is of the day that asked for it, and an amount of the day it is")
    func afterMidnight() {
        let monday = Self.sunday + 1
        let off = Self.row("surah:67", state: "rest", target: 0, tap: "", step: 0)
        let once = [Self.day(rows: [Self.surah(), Self.row()]), Self.day(monday, rows: [off, Self.row()])]
        let daily = [Self.day(rows: [Self.surah(byHand: 1)]), Self.day(monday, rows: [Self.surah()])]
        func day(_ wird: String, back: Bool = false, shown: Int, in days: [SavedWirdDay]) -> Int? {
            WirdStore.pressed(wird, back: back, shown: shown, today: monday, in: days)?.day.day
        }
        #expect(day("surah:67", shown: Self.sunday, in: once) == Self.sunday)
        #expect(day("reading", shown: Self.sunday, in: once) == monday)
        #expect(day("surah:67", shown: Self.sunday, in: daily) == monday)
        #expect(day("surah:67", back: true, shown: Self.sunday, in: daily) == Self.sunday)
        // Drawn today, or by a version that did not say when.
        #expect(day("surah:67", back: true, shown: monday, in: daily) == monday)
        #expect(day("surah:67", back: true, shown: 0, in: daily) == monday)
        // Given up since.
        #expect(day("surah:18", shown: Self.sunday, in: once) == nil)
        // The buttons carry the day they were drawn on.
        #expect(once[0].shown(counts: [:]).rows.map(\.day) == [Self.sunday, Self.sunday])
    }
}
