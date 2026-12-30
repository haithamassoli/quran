import Foundation
import Shared

/// The app's side of the widget «وردي»: writes the days the shared `WirdCenter` reports to the App Group, and reads
/// back what the widget's buttons counted there (`WirdTaps`), which only the extension writes.
@MainActor
final class WirdWidgets: @preconcurrency WirdWidgetHost {
    static let shared = WirdWidgets()

    func showDays(days: [WirdCardDay]) {
        ReadingStore.update(.dailyWird, to: days.map(SavedWirdDay.init))
    }

    func tapped() -> [WirdTapped] {
        WirdTaps.recent(today: LocalDay.number(of: .now)).map {
            WirdTapped(day: Int32($0.day), counts: $0.counts.mapValues { KotlinInt(int: Int32(clamping: $0)) })
        }
    }
}

private extension SavedWirdDay {
    init(day: WirdCardDay) {
        self.init(
            day: Int(day.day), state: day.state, done: Int(day.done), asked: Int(day.asked), share: day.share,
            finished: day.finished, note: day.note, rows: day.rows.map(SavedWirdRow.init)
        )
    }
}

private extension SavedWirdRow {
    init(row: WirdCardRow) {
        self.init(
            id: row.id, name: row.name, state: row.state, value: Int(row.value), target: Int(row.target),
            first: Int(row.first), last: Int(row.last), whole: row.whole, detail: row.detail, finished: row.finished,
            tap: row.tap, step: Int(row.step), tapped: Int(row.tapped),
            tappedBack: Int(row.tappedBack), byHand: Int(row.byHand), seconds: Int(row.seconds),
            pageSeconds: Int(row.pageSeconds), seen: Int(row.seen), part: row.part,
            since: Int(row.since), left: Int(row.left), end: Int(row.end)
        )
    }
}
