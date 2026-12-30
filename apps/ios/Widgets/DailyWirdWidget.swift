import AppIntents
import SwiftUI
import UserNotifications
import WidgetKit

/// «وردي»: the wirds of the day, each with a button that adds to it or marks it without opening the app.
///
/// The extension cannot reach the record: the buttons count in the App Group (`WirdTaps`) and the app takes the counts
/// in when it next runs. See `SavedWirdDay`. The views are in `DailyWirdCards.swift`.
@available(iOSApplicationExtension 17.0, *)
enum DailyWirdFace: WidgetFace {
    static let kind = ReadingStore.Kind.dailyWird.rawValue
    static let title = "وردي"
    static let detail = "أوراد يومك، ولكل ورد زرّه"
    static let families: [WidgetFamily] = [
        .systemSmall, .systemMedium, .systemLarge, .systemExtraLarge,
        .accessoryCircular, .accessoryRectangular, .accessoryInline
    ]
    static var provider: DailyWirdProvider { DailyWirdProvider() }

    static func name(in family: WidgetFamily) -> WidgetName { .dailyWird }
    static func card(_ entry: DailyWirdProvider.Entry) -> some View { DailyWirdCard(entry: entry) }
}

/// «ورد واحد»: the wird the reader chose for this copy (`EditWird`), or the next still to read.
@available(iOSApplicationExtension 17.0, *)
enum OneWirdFace: WidgetFace {
    static let kind = ReadingStore.Kind.oneWird.rawValue
    static let title = "ورد واحد"
    static let detail = "ورد تختاره، أو التالي من أوراد اليوم"
    static let families: [WidgetFamily] = [
        .systemSmall, .systemMedium, .systemLarge, .accessoryCircular, .accessoryRectangular, .accessoryInline
    ]
    static var provider: DailyWirdProvider { DailyWirdProvider() }

    static func name(in family: WidgetFamily) -> WidgetName { .dailyWird }
    static func card(_ entry: DailyWirdProvider.Entry) -> some View { DailyWirdCard(entry: entry, one: true) }
}

/// One press on the button of a wird: a step more of it, a surah marked as read, or the same taken back.
@available(iOSApplicationExtension 17.0, *)
struct PressWird: AppIntent {
    static var title: LocalizedStringResource { "إضافة إلى وردي" }
    static var isDiscoverable: Bool { false }

    /// The id of its row.
    @Parameter(title: "الورد")
    var wird: String

    @Parameter(title: "تراجع", default: false)
    var back: Bool

    /// The day the widget was drawn for, which can be over by the time of the press.
    @Parameter(title: "اليوم", default: 0)
    var day: Int

    init() {}

    init(_ wird: String, back: Bool, day: Int) {
        self.wird = wird
        self.back = back
        self.day = day
    }

    @MainActor
    func perform() async throws -> some IntentResult {
        let days = WirdStore.load() ?? []
        guard let (day, row) = WirdStore.pressed(
            wird, back: back, shown: day, today: LocalDay.number(of: .now), in: days
        ) else { return .result() }
        let order = WirdOrder.load(day: day.day, at: .now)?.ids
        let before = day.shown(in: days, counts: WirdTaps.all(), order: order)
        guard WirdTaps.press(row, back: back, on: day.day) else { return .result() }
        WirdOrder(
            day: day.day, ids: before.rows.map(\.id), pressed: wird, until: .now + WirdOrder.hold
        ).save()
        for kind in [DailyWirdFace.kind, OneWirdFace.kind] { WidgetCenter.shared.reloadTimelines(ofKind: kind) }
        // One press after the other: a second one while the first waits for the system would not see what that dropped.
        let settling = Task { [before = Self.settling] in
            await before?.value
            await settleReminders(of: day.day, with: day.shown(in: days, counts: WirdTaps.all()))
        }
        Self.settling = settling
        await settling.value
        return .result()
    }

    @MainActor private static var settling: Task<Void, Never>?

    /// The app would drop a reminder only when it next plans them: what was done here must not ring tonight. Taken back
    /// here, it rings again.
    @MainActor
    private func settleReminders(of today: Int, with shown: WirdShown) async {
        let center = UNUserNotificationCenter.current()
        let dropped = DroppedReminders.load().filter { WirdActions.mark(of: $0.content)?.day == today }
        let returning = DroppedReminders.returning(on: today, with: shown, among: dropped)
        let pending = await center.pendingNotificationRequests()
        for request in returning {
            // One the system refuses has no reminder until the app plans it again.
            try? await center.add(DroppedReminders.named(request, among: pending.map(\.identifier)))
        }
        let answered = WirdActions.answered(on: today, by: shown, among: pending)
        center.removePendingNotificationRequests(withIdentifiers: answered.map(\.identifier))
        let gone = Set((returning + answered).map(\.identifier))
        DroppedReminders.save(dropped.filter { !gone.contains($0.identifier) } + answered)
    }
}

// MARK: - Timeline

@available(iOSApplicationExtension 17.0, *)
struct DailyWirdProvider: TimelineProvider {
    struct Day {
        let shown: WirdShown
        let week: [WirdShown.Mark]
        /// The place of the day in its week.
        let place: Int
        /// The wird that was pressed a moment ago, which one that shows a wird alone goes on showing (`WirdOrder`).
        var pressed: String?
    }

    enum Plan {
        /// The app has not run since this widget exists, or not for longer than the days it wrote.
        case unknown
        /// No wird yet.
        case none
        case day(Day)
    }

    struct Entry: TimelineEntry {
        let date: Date
        let plan: Plan
    }

    func placeholder(in context: Context) -> Entry {
        let rows = ["الختمة", "القراءة", "التفسير"].map {
            WirdRow(
                id: $0, name: $0, state: .due, value: 2, target: 5, line: $0, rest: $0, tap: WirdTaps.pages, step: 1,
                byHand: 0, part: ""
            )
        }
        let shown = WirdShown(
            rows: rows, waiting: [], done: 1, asked: 3, share: 0.5, mark: .part(0.5), finished: "", note: nil
        )
        return Entry(date: .now, plan: .day(Day(shown: shown, week: Array(repeating: .due, count: 7), place: 0)))
    }

    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) {
        completion(entry(at: .now, WirdStore.load(), WirdTaps.all()))
    }

    // The app reloads it when the record changes, a button after each press; the rest is the coming midnights, and the
    // moment after a press at which the rows take their places again.
    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        let days = WirdStore.load()
        let counts = WirdTaps.all()
        let now = Date.now
        var dates = LocalDay.starts(from: now, count: 3)
        if let order = WirdOrder.load(day: LocalDay.number(of: now), at: now) { dates.append(order.until) }
        completion(Timeline(entries: dates.sorted().map { entry(at: $0, days, counts) }, policy: .atEnd))
    }

    private func entry(at date: Date, _ days: [SavedWirdDay]?, _ counts: [Int: [String: Int]]) -> Entry {
        guard let days else { return Entry(date: date, plan: .unknown) }
        guard !days.isEmpty else { return Entry(date: date, plan: .none) }
        guard let (today, week) = WirdStore.week(of: LocalDay.number(of: date), in: days) else {
            return Entry(date: date, plan: .unknown)
        }
        let order = WirdOrder.load(day: today.day, at: date)
        return Entry(date: date, plan: .day(Day(
            shown: today.shown(in: days, counts: counts, order: order?.ids),
            week: week.map { $0?.shown(in: days, counts: counts).mark ?? .off },
            place: today.day - WirdStore.weekStart(today.day),
            pressed: order?.pressed
        )))
    }
}
