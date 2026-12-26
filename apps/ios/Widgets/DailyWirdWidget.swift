import AppIntents
import SwiftUI
import UserNotifications
import WidgetKit

/// «وردي»: the day's portion of the reader's wird, a + that adds to it without opening the app, and the week so far.
///
/// The extension cannot reach the record: the + counts in the App Group (`WirdTaps`) and the app takes the counts in
/// when it next runs. See `SavedWirdDay`.
@available(iOSApplicationExtension 17.0, *)
enum DailyWirdFace: WidgetFace {
    static let kind = WirdStore.kind
    static let title = "وردي"
    static let detail = "وردك اليومي من القراءة، وأضف إليه بلمسة"
    static let families: [WidgetFamily] = [
        .systemSmall, .systemMedium, .accessoryCircular, .accessoryRectangular, .accessoryInline
    ]
    static var provider: DailyWirdProvider { DailyWirdProvider() }

    static func name(in family: WidgetFamily) -> WidgetName { .dailyWird }
    static func card(_ entry: DailyWirdProvider.Entry) -> some View { DailyWirdCard(entry: entry) }
}

/// One tap on the +: a step of what the day's wird counts, pages or minutes.
@available(iOSApplicationExtension 17.0, *)
struct AddWird: AppIntent {
    static var title: LocalizedStringResource { "إضافة إلى وردي" }
    static var isDiscoverable: Bool { false }

    @MainActor
    func perform() async throws -> some IntentResult {
        let today = LocalDay.number(of: .now)
        guard let day = WirdStore.load()?.first(where: { $0.day == today }) else { return .result() }
        let before = day.shown(counted: WirdTaps.count(day: today, tap: day.tap))
        WirdTaps.add(day.step, of: day.tap, on: today)
        let after = day.shown(counted: WirdTaps.count(day: today, tap: day.tap))
        WidgetCenter.shared.reloadTimelines(ofKind: WirdStore.kind)
        // The app would drop the reminder only when it next plans them: a wird done here must not ring tonight.
        // The reminder of a day with another wird to read stays.
        if after.finished, !before.finished, day.alone {
            let center = UNUserNotificationCenter.current()
            let pending = WirdActions.pending(on: today, among: await center.pendingNotificationRequests())
            center.removePendingNotificationRequests(withIdentifiers: pending)
        }
        return .result()
    }
}

// MARK: - Timeline

@available(iOSApplicationExtension 17.0, *)
struct DailyWirdProvider: TimelineProvider {
    enum Plan {
        /// The app has not run since this widget exists, or not for longer than the days it wrote.
        case unknown
        /// No wird yet.
        case none
        /// `today` is the place of the day in its week.
        case day(WirdShown, week: [WirdShown.Mark], today: Int)

        func digits(western: Bool) -> Self {
            guard case let .day(shown, week, today) = self else { return self }
            return .day(shown.digits(western: western), week: week, today: today)
        }
    }

    struct Entry: TimelineEntry {
        let date: Date
        let plan: Plan
    }

    func placeholder(in context: Context) -> Entry {
        let sample = SavedWirdDay(
            day: 0, state: "due", value: 10, target: 15, detail: "من ١٥ دقيقة", done: "", tap: "minutes", step: 5,
            tapped: 0, alone: true
        )
        let week = Array(repeating: WirdShown.Mark.due, count: 7)
        return Entry(date: .now, plan: .day(sample.shown(counted: 0), week: week, today: 0))
    }

    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) {
        completion(entry(at: .now, WirdStore.load()))
    }

    // The app reloads it when the record changes, the + after each tap; the rest is the coming midnights.
    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        let days = WirdStore.load()
        let entries = LocalDay.starts(from: .now, count: 3).map { entry(at: $0, days) }
        completion(Timeline(entries: entries, policy: .atEnd))
    }

    private func entry(at date: Date, _ days: [SavedWirdDay]?) -> Entry {
        guard let days else { return Entry(date: date, plan: .unknown) }
        guard !days.isEmpty else { return Entry(date: date, plan: .none) }
        guard let (today, week) = WirdStore.week(of: LocalDay.number(of: date), in: days) else {
            return Entry(date: date, plan: .unknown)
        }
        let shown = { (day: SavedWirdDay) in day.shown(counted: WirdTaps.count(day: day.day, tap: day.tap)) }
        let marks = week.map { $0.map(shown)?.mark ?? .off }
        let place = today.day - WirdStore.weekStart(today.day)
        return Entry(date: date, plan: .day(shown(today), week: marks, today: place))
    }
}

// MARK: - Cards

@available(iOSApplicationExtension 17.0, *)
private struct DailyWirdCard: View {
    @Environment(\.westernDigits) private var western
    @Environment(\.widgetFamily) private var family
    @Environment(\.widgetContentMargins) private var margins
    let entry: DailyWirdProvider.Entry

    private var plan: DailyWirdProvider.Plan { entry.plan.digits(western: western) }

    var body: some View {
        let url = ReadingRoute.url("wird")
        switch family {
        case .accessoryCircular, .accessoryRectangular, .accessoryInline:
            accessory
                // The panels of the Home Screen reach its edges; the Lock Screen keeps the system's margins.
                .padding(margins)
                .containerBackground(for: .widget) { Color.clear }
                .widgetURL(url)
        default:
            home.panel(opens: url)
        }
    }

    @ViewBuilder
    private var home: some View {
        switch plan {
        case .unknown: OpenAppCard()
        // No wird yet: it invites the reader to set one, and opens «وردي» for it.
        case .none: Message(text: "ابدأ وردك", symbol: "book.fill")
        case let .day(shown, week, today):
            if family == .systemSmall {
                SmallWird(shown: shown)
            } else {
                MediumWird(shown: shown, week: week, today: today)
            }
        }
    }

    @ViewBuilder
    private var accessory: some View {
        switch (plan, family) {
        case let (.day(shown, _, _), .accessoryCircular):
            Gauge(value: shown.progress) {
                Text("وردي")
            } currentValueLabel: {
                Text(shown.value.digits(western: western))
            }
            .gaugeStyle(.accessoryCircularCapacity)
            .accessibilityLabel("وردي: \(shown.value.digits(western: western)) \(shown.text)")
        case let (.day(shown, _, _), .accessoryRectangular):
            VStack(alignment: .leading, spacing: 2) {
                Text("وردي").font(.headline).widgetAccentable()
                Text(shown.finished ? shown.text : "\(shown.value.digits(western: western)) \(shown.text)")
                    .font(.subheadline)
                    .minimumScaleFactor(0.8)
                ProgressView(value: shown.progress)
            }
            .lineLimit(1)
            .frame(maxWidth: .infinity, alignment: .leading)
        case let (.day(shown, _, _), _):
            let done = shown.finished ? "" : shown.value.digits(western: western) + " "
            Text("وردي · \(done)\(shown.text)")
        case (.none, .accessoryInline):
            Text("ابدأ وردك")
        case (.none, _):
            VStack(spacing: 2) {
                Image(systemName: "book").font(.title3)
                Text("ابدأ وردك").font(.caption).minimumScaleFactor(0.7)
            }
        case (.unknown, _):
            Image(systemName: "book.closed").font(.title3).accessibilityLabel("افتح آي وبيان لتحديث الأداة")
        }
    }
}

/// The ring over the name and the +.
@available(iOSApplicationExtension 17.0, *)
private struct SmallWird: View {
    let shown: WirdShown

    var body: some View {
        VStack(spacing: 4) {
            DayRing(shown: shown).frame(maxWidth: .infinity, maxHeight: .infinity)
            HStack(spacing: 4) {
                WirdName(shown: shown).padding(.leading, 6)
                AddButton().frame(width: 44, height: 44)
            }
        }
        .padding(Metric.padding)
    }
}

/// The ring, the name and the +, over the week.
@available(iOSApplicationExtension 17.0, *)
private struct MediumWird: View {
    let shown: WirdShown
    let week: [WirdShown.Mark]
    /// The place of today in the week.
    let today: Int

    var body: some View {
        VStack(spacing: 6) {
            HStack(spacing: 14) {
                DayRing(shown: shown)
                WirdName(shown: shown, large: true)
                AddButton().frame(width: 60)
            }
            .frame(maxHeight: .infinity)
            WeekTiles(week: week, today: today).frame(height: 50)
        }
        .padding(Metric.padding)
    }
}

private struct WirdName: View {
    @Environment(\.tones) private var tones
    @Environment(\.westernDigits) private var western
    let shown: WirdShown
    var large = false

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("وردي").font(large ? .title3.bold() : .subheadline.bold())
            Text(shown.text).font(large ? .subheadline : .caption2).foregroundStyle(tones.secondaryText)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

private struct DayRing: View {
    @Environment(\.westernDigits) private var western
    let shown: WirdShown

    var body: some View {
        WavyRing(
            progress: shown.progress, number: shown.value.digits(western: western),
            spoken: "\(shown.value.digits(western: western)) \(shown.text)"
        )
    }
}

/// The days of the week from Saturday in connected tiles, read from the right as the week of the app's screen; today
/// in a pill.
private struct WeekTiles: View {
    @Environment(\.tones) private var tones
    /// س for السبت to ج for الجمعة.
    private static let initials = ["س", "ح", "ن", "ث", "ر", "خ", "ج"]
    let week: [WirdShown.Mark]
    let today: Int

    var body: some View {
        HStack(spacing: 3) {
            ForEach(Array(zip(Self.initials, week).enumerated()), id: \.offset) { index, day in
                let cell = VStack(spacing: 3) {
                    Text(day.0)
                        .font(.system(size: 12, weight: index == today ? .bold : .medium))
                        .foregroundStyle(index == today ? tones.onPrimary : tones.secondaryText)
                    DayMark(mark: day.1).frame(width: 17, height: 17)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                if index == today {
                    cell.ground(tones.primary, in: Capsule(), standsOut: true)
                } else {
                    cell.ground(tones.tile, in: ConnectedTile(first: index == 0, last: index == week.count - 1))
                }
            }
        }
    }
}

private struct DayMark: View {
    @Environment(\.tones) private var tones
    @Environment(\.widgetRenderingMode) private var rendering
    let mark: WirdShown.Mark

    var body: some View {
        switch mark {
        case .done:
            ZStack {
                // A tinted Home Screen paints all that is accentable one colour: a check in a filled disc would vanish.
                if rendering == .fullColor {
                    Circle().fill(tones.accent)
                    check.foregroundStyle(tones.onAccent)
                } else {
                    Circle().stroke(lineWidth: 1.5)
                    check
                }
            }
            .widgetAccentable()
            .accessibilityLabel("تمّ")
        case let .part(progress):
            ZStack {
                ring
                RingArc(start: 0, end: min(progress, 1))
                    .stroke(tones.accent, style: StrokeStyle(lineWidth: 2.4, lineCap: .round))
                    .widgetAccentable()
            }
            .accessibilityLabel("بعضه")
        case .due:
            ring.accessibilityLabel("لم يُقرأ")
        case .off:
            Capsule().fill(tones.secondaryText).frame(width: 8, height: 2).accessibilityLabel("لا ورد")
        }
    }

    private var check: some View { Image(systemName: "checkmark").font(.system(size: 8, weight: .heavy)) }

    /// See-through: it stands on a tile, or on the pill of today.
    private var ring: some View {
        RingArc(start: 0, end: 1).stroke(tones.secondaryText.opacity(0.35), lineWidth: 2.4)
    }
}

/// The + of the widget: a step of the day's wird. It stays once the portion is done, for what is read beyond it. It
/// fills its place.
@available(iOSApplicationExtension 17.0, *)
private struct AddButton: View {
    @Environment(\.tones) private var tones
    var body: some View {
        Button(intent: AddWird()) {
            Image(systemName: "plus")
                .font(.system(size: 20, weight: .semibold))
                .foregroundStyle(tones.onAccent)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .ground(tones.accent, in: RoundedRectangle(cornerRadius: 28, style: .continuous), standsOut: true)
        }
        .buttonStyle(.plain)
        .accessibilityLabel("إضافة إلى وردي")
    }
}
