import SwiftUI
import WidgetKit

/// The next prayer on the Lock Screen, in the three shapes iOS has there. It reads the same days as the prayer widget
/// of the Home Screen, and the system draws the countdown.
enum NextPrayerFace: WidgetFace {
    static let kind = "next-prayer"
    static let title = "الصلاة القادمة"
    static let detail = "اسم الصلاة القادمة ووقتها والوقت المتبقّي على شاشة القفل"
    static let families: [WidgetFamily] = [.accessoryCircular, .accessoryRectangular, .accessoryInline]
    static var provider: PrayerTimeline { PrayerTimeline(showPrayerTimes: true) }

    static func name(in family: WidgetFamily) -> WidgetName { .nextPrayer }
    static func card(_ entry: PrayerEntry) -> some View {
        NextPrayerCard(entry: entry)
            .lineLimit(1)
            .minimumScaleFactor(0.6)
            .modifier(LockScreenGround())
            .widgetURL(ReminderRoute.url)
    }
}

private struct NextPrayerCard: View {
    @Environment(\.westernDigits) private var western
    @Environment(\.widgetFamily) private var family
    let entry: PrayerEntry

    var body: some View {
        if let day = entry.today, let next = entry.next?.digits(western: western) {
            switch family {
            case .accessoryCircular: circle(day, next)
            case .accessoryInline: Label(line(next), systemImage: "moon.stars")
            default: rectangle(day, next)
            }
        } else if family == .accessoryCircular {
            Image(systemName: "book.closed").accessibilityLabel("افتح آي وبيان لتحديث الأداة")
        } else {
            Text("افتح آي وبيان لتحديث الأداة").lineLimit(family == .accessoryInline ? 1 : 2)
        }
    }

    /// A `String`, not a literal in the view: SwiftUI isolates the values of a localized literal from each other, and a
    /// line of nothing but isolates runs left to right, with the time before the prayer.
    private func line(_ next: WidgetDay.Prayer) -> String { "\(next.name) \(next.time)" }

    /// The ring fills from the prayer before to this one.
    @ViewBuilder
    private func circle(_ day: WidgetDay, _ next: WidgetDay.Prayer) -> some View {
        let words = VStack(spacing: 0) {
            Text(next.name).font(.caption2.weight(.semibold))
            Text(next.time).font(.caption2)
        }
        if day.display == .timetable {
            words.padding(4)
        } else {
            let start = min(entry.previous ?? day.start, next.date)
            ProgressView(timerInterval: start...next.date, countsDown: false) {
                EmptyView()
            } currentValueLabel: {
                words
            }
            .progressViewStyle(.circular)
        }
    }

    private func rectangle(_ day: WidgetDay, _ next: WidgetDay.Prayer) -> some View {
        VStack(alignment: .leading, spacing: 1) {
            Label("الصلاة القادمة · \(day.city)", systemImage: "moon.stars").font(.caption)
            Text(line(next)).font(.headline).widgetAccentable()
            if day.display != .timetable {
                Text(timerInterval: entry.date...max(entry.date, next.date), countsDown: true)
                    .font(.subheadline.monospacedDigit())
                    .multilineTextAlignment(.leading)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// The Lock Screen draws its own material behind the circle; the other shapes stand on the wallpaper. All keep the
/// margins of the system, which the panels of the Home Screen do without.
private struct LockScreenGround: ViewModifier {
    func body(content: Content) -> some View {
        if #available(iOSApplicationExtension 17.0, *) {
            content.modifier(SystemMargins()).containerBackground(for: .widget) { AccessoryWidgetBackground() }
        } else {
            content
        }
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct SystemMargins: ViewModifier {
    @Environment(\.widgetContentMargins) private var margins

    func body(content: Content) -> some View { content.padding(margins) }
}
