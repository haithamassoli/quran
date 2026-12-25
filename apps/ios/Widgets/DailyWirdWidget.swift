import AppIntents
import SwiftUI
import UserNotifications
import WidgetKit

/// «وردي»: the day's portion of the reader's wird, a + that adds to it without opening the app, and the week so far.
///
/// The extension cannot reach the record: the + counts in the App Group (`WirdTaps`) and the app takes the counts in
/// when it next runs. See `SavedWirdDay`.
@available(iOSApplicationExtension 17.0, *)
struct DailyWirdWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: WirdStore.kind, provider: DailyWirdProvider()) { entry in
            DailyWirdCard(entry: entry)
        }
        .configurationDisplayName("وردي")
        .description("وردك اليومي من القراءة، وأضف إليه بلمسة")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryCircular, .accessoryRectangular, .accessoryInline])
    }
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
private struct DailyWirdProvider: TimelineProvider {
    enum Plan {
        /// The app has not run since this widget exists, or not for longer than the days it wrote.
        case unknown
        /// No wird yet.
        case none
        case day(WirdShown, week: [WirdShown.Mark])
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
        return Entry(date: .now, plan: .day(sample.shown(counted: 0), week: Array(repeating: .due, count: 7)))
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
        return Entry(date: date, plan: .day(shown(today), week: week.map { $0.map(shown)?.mark ?? .off }))
    }
}

// MARK: - Cards

@available(iOSApplicationExtension 17.0, *)
private struct DailyWirdCard: View {
    @Environment(\.widgetFamily) private var family
    let entry: DailyWirdProvider.Entry

    var body: some View {
        let url = ReadingRoute.url("wird")
        switch family {
        case .accessoryCircular, .accessoryRectangular, .accessoryInline:
            accessory
                .containerBackground(for: .widget) { Color.clear }
                .widgetURL(url)
                .arabicReminder()
        default:
            home.reminderCard(opens: url)
        }
    }

    @ViewBuilder
    private var home: some View {
        switch entry.plan {
        case .unknown: OpenAppCard()
        case .none: Invitation()
        case let .day(shown, week):
            if family == .systemSmall {
                SmallWird(shown: shown)
            } else {
                MediumWird(shown: shown, week: week)
            }
        }
    }

    @ViewBuilder
    private var accessory: some View {
        switch (entry.plan, family) {
        case let (.day(shown, _), .accessoryCircular):
            Gauge(value: shown.progress) {
                Text("وردي")
            } currentValueLabel: {
                Text(shown.value.arabicDigits)
            }
            .gaugeStyle(.accessoryCircularCapacity)
            .accessibilityLabel("وردي: \(shown.value.arabicDigits) \(shown.text)")
        case let (.day(shown, _), .accessoryRectangular):
            VStack(alignment: .leading, spacing: 2) {
                Text("وردي").font(.headline).widgetAccentable()
                Text(shown.finished ? shown.text : "\(shown.value.arabicDigits) \(shown.text)")
                    .font(.subheadline)
                    .minimumScaleFactor(0.8)
                ProgressView(value: shown.progress)
            }
            .lineLimit(1)
            .frame(maxWidth: .infinity, alignment: .leading)
        case let (.day(shown, _), _):
            Text(shown.finished ? "وردي · \(shown.text)" : "وردي · \(shown.value.arabicDigits) \(shown.text)")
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

/// No wird yet: the widget invites the reader to set one, and opens «وردي» for it.
private struct Invitation: View {
    var body: some View {
        VStack(spacing: 6) {
            Image(systemName: "book").font(.title2).foregroundStyle(.tint).widgetAccentable()
            Text("ابدأ وردك").font(.headline)
        }
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct SmallWird: View {
    let shown: WirdShown

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            // The ring on the right, where a line starts; the + across from it.
            HStack(alignment: .top) {
                WavyRing(shown: shown, line: 5, font: .title3.bold())
                    .frame(width: 64, height: 64)
                Spacer(minLength: 4)
                AddButton(filled: false, size: 34)
            }
            Spacer(minLength: 4)
            Text("وردي").font(.headline)
            Text(shown.text).font(.caption).foregroundStyle(.secondary).minimumScaleFactor(0.8)
        }
        .lineLimit(1)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct MediumWird: View {
    let shown: WirdShown
    let week: [WirdShown.Mark]

    var body: some View {
        VStack(spacing: 8) {
            HStack(spacing: 12) {
                WavyRing(shown: shown, line: 5, font: .title3.bold())
                    .frame(width: 64, height: 64)
                VStack(alignment: .leading, spacing: 2) {
                    Text("وردي").font(.headline)
                    Text(shown.text).font(.subheadline).foregroundStyle(.secondary).minimumScaleFactor(0.8)
                }
                .lineLimit(1)
                Spacer(minLength: 4)
                AddButton(filled: true, size: 52)
            }
            Spacer(minLength: 0)
            WeekRow(week: week)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

/// The days of the week from Saturday, read from the right as the week of the app's screen.
private struct WeekRow: View {
    /// س for السبت to ج for الجمعة.
    private static let initials = ["س", "ح", "ن", "ث", "ر", "خ", "ج"]
    let week: [WirdShown.Mark]

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Array(zip(Self.initials, week).enumerated()), id: \.offset) { _, day in
                HStack(spacing: 3) {
                    Text(day.0).font(.caption2.weight(.medium)).foregroundStyle(.secondary)
                    DayMark(mark: day.1).frame(width: 16, height: 16)
                }
                .frame(maxWidth: .infinity)
            }
        }
    }
}

private struct DayMark: View {
    @Environment(\.widgetRenderingMode) private var rendering
    let mark: WirdShown.Mark

    var body: some View {
        switch mark {
        case .done:
            ZStack {
                // A tinted Home Screen paints all that is accentable one colour: a check in a filled disc would vanish.
                if rendering == .fullColor {
                    Circle().fill(.tint)
                    Image(systemName: "checkmark").font(.system(size: 8, weight: .heavy)).foregroundStyle(.white)
                } else {
                    Circle().stroke(lineWidth: 1.5)
                    Image(systemName: "checkmark").font(.system(size: 8, weight: .heavy))
                }
            }
            .widgetAccentable()
            .accessibilityLabel("تمّ")
        case let .part(progress):
            ZStack {
                Circle().stroke(.tint.opacity(0.2), lineWidth: 2)
                RingArc(start: 0, end: min(progress, 1))
                    .stroke(.tint, style: StrokeStyle(lineWidth: 2, lineCap: .round))
                    .widgetAccentable()
            }
            .accessibilityLabel("بعضه")
        case .due:
            Circle().stroke(.secondary.opacity(0.6), lineWidth: 1.5).accessibilityLabel("لم يُقرأ")
        case .off:
            Capsule().fill(.secondary.opacity(0.6)).frame(width: 8, height: 2).accessibilityLabel("لا ورد")
        }
    }
}

/// The + of the widget: a step of the day's wird. It stays once the portion is done, for what is read beyond it.
@available(iOSApplicationExtension 17.0, *)
private struct AddButton: View {
    @Environment(\.widgetRenderingMode) private var rendering
    let filled: Bool
    let size: CGFloat

    var body: some View {
        let solid = filled && rendering == .fullColor
        Button(intent: AddWird()) {
            Image(systemName: "plus")
                .font(.system(size: size * 0.42, weight: .semibold))
                .foregroundStyle(solid ? AnyShapeStyle(.white) : AnyShapeStyle(.tint))
                .frame(width: size, height: size)
                .background(
                    RoundedRectangle(cornerRadius: size * 0.3, style: .continuous)
                        .fill(solid ? AnyShapeStyle(.tint) : AnyShapeStyle(.tint.opacity(0.16)))
                )
                .widgetAccentable()
        }
        .buttonStyle(.plain)
        .accessibilityLabel("إضافة إلى وردي")
    }
}

/// The app's ring of the day: wavy where it is filled, a thin plain track for the rest, and the number within. It fills
/// from the top towards the left, the way a line runs here.
private struct WavyRing: View {
    let shown: WirdShown
    let line: CGFloat
    let font: Font

    var body: some View {
        let progress = shown.progress
        ZStack {
            // The track stops short of the filled part on both ends, as the app's ring does.
            if progress < 1 {
                RingArc(start: min(progress + 0.04, 1), end: progress > 0 ? 0.96 : 1, inset: line)
                    .stroke(.tint.opacity(0.18), style: StrokeStyle(lineWidth: line * 0.6, lineCap: .round))
            }
            if progress > 0 {
                RingArc(start: 0, end: progress, inset: line, waves: 12, amplitude: line * 0.45)
                    .stroke(.tint, style: StrokeStyle(lineWidth: line, lineCap: .round, lineJoin: .round))
                    .widgetAccentable()
            }
            Text(shown.value.arabicDigits)
                .font(font)
                .minimumScaleFactor(0.5)
                .lineLimit(1)
                .padding(line * 2.5)
        }
        .accessibilityElement()
        .accessibilityLabel("\(shown.value.arabicDigits) \(shown.text)")
    }
}

/// A part of a circle from the fraction `start` to `end`, counted from the top towards the left, its radius waving
/// `amplitude` either side `waves` times a turn.
private struct RingArc: Shape {
    let start: Double
    let end: Double
    var inset: CGFloat = 0
    var waves = 0
    var amplitude: CGFloat = 0

    func path(in rect: CGRect) -> Path {
        let center = CGPoint(x: rect.midX, y: rect.midY)
        let radius = min(rect.width, rect.height) / 2 - inset / 2 - amplitude
        let steps = max(2, Int(360 * (end - start)))
        var path = Path()
        for step in 0...steps {
            let turn = start + (end - start) * Double(step) / Double(steps)
            // Screen angles grow clockwise; less is towards the left from the top.
            let angle = -Double.pi / 2 - turn * 2 * .pi
            let wave = amplitude * CGFloat(sin(turn * 2 * .pi * Double(waves)))
            let point = CGPoint(
                x: center.x + (radius + wave) * CGFloat(cos(angle)),
                y: center.y + (radius + wave) * CGFloat(sin(angle))
            )
            if step == 0 { path.move(to: point) } else { path.addLine(to: point) }
        }
        return path
    }
}
