import SwiftUI
import WidgetKit

@main
struct ReminderWidgets: WidgetBundle {
    var body: some Widget {
        PrayerWidget()
        NextPrayerWidget()
        BookmarksWidget()
        WirdWidget()
        AyahWidget()
        DhikrWidget()
        DuaWidget()
        if #available(iOSApplicationExtension 17.0, *) {
            TasbihWidget()
            DailyWirdWidget()
            WorshipActivityWidget()
            RecitationWidget()
        }
    }
}

private struct PrayerWidget: Widget {
    var body: some WidgetConfiguration { DailyKind.prayer.configuration }
}

private struct DhikrWidget: Widget {
    var body: some WidgetConfiguration { DailyKind.dhikr.configuration }
}

private struct DuaWidget: Widget {
    var body: some WidgetConfiguration { DailyKind.dua.configuration }
}

private enum DailyKind: String {
    case prayer, dhikr, dua

    private var name: WidgetName {
        switch self {
        case .prayer: .prayer
        case .dhikr: .dhikr
        case .dua: .dua
        }
    }

    var title: String {
        switch self {
        case .prayer: "مواقيت الصلاة"
        case .dhikr: "الأذكار"
        case .dua: "الأدعية"
        }
    }

    var detail: String {
        switch self {
        case .prayer: "صلوات اليوم والوقت المتبقّي للصلاة القادمة"
        case .dhikr: "ذِكر كل يوم على شاشتك الرئيسية"
        case .dua: "دعاء كل يوم على شاشتك الرئيسية"
        }
    }

    @MainActor
    var configuration: some WidgetConfiguration {
        StaticConfiguration(kind: rawValue, provider: PrayerTimeline(showPrayerTimes: self == .prayer)) { entry in
            DailyCard(kind: self, entry: entry).look(of: name)
        }
        .configurationDisplayName(title)
        .description(detail)
        .supportedFamilies([.systemSmall, .systemMedium])
        .contentMarginsDisabled()
    }
}

private struct DailyCard: View {
    @Environment(\.tones) private var tones
    @Environment(\.westernDigits) private var western
    let kind: DailyKind
    let entry: PrayerEntry

    @ViewBuilder
    var body: some View {
        if let day = entry.today, let next = entry.next {
            switch kind {
            case .prayer:
                PrayerCard(
                    day: day.digits(western: western), next: next.digits(western: western), date: entry.date
                )
            case .dhikr:
                QuoteCard(
                    title: "ذكر اليوم", text: day.dhikr, icon: Image(systemName: "star.fill"),
                    color: tones.onSecondary, onColor: tones.secondary
                )
                .foregroundStyle(tones.onSecondary)
                .panel(tones.secondary, decor: tones.onSecondary)
            case .dua:
                QuoteCard(
                    title: "دعاء اليوم", text: day.dua, icon: Image("raised-hands"), color: tones.onTertiary,
                    onColor: tones.tertiary
                )
                .foregroundStyle(tones.onTertiary)
                .panel(tones.tertiary, decor: tones.onTertiary)
            }
        } else {
            OpenAppCard().panel()
        }
    }
}

/// The text of the day, as large as it fits, under its badge.
private struct QuoteCard: View {
    let title: String
    let text: String
    let icon: Image
    let color: Color
    let onColor: Color

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 8) {
                Badge(icon: icon, size: 32, color: color, onColor: onColor)
                Text(title).font(.subheadline.weight(.semibold)).lineLimit(1).minimumScaleFactor(0.7)
            }
            Text(text)
                .font(.largeTitle.bold())
                .minimumScaleFactor(0.3)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        }
        .padding(Metric.textPadding)
    }
}

// MARK: - Prayers

private struct PrayerCard: View {
    @Environment(\.tones) private var tones
    @Environment(\.widgetFamily) private var family
    let day: WidgetDay
    let next: WidgetDay.Prayer
    let date: Date

    var body: some View {
        if family == .systemSmall {
            NextPrayer(day: day, next: next, date: date)
                .foregroundStyle(tones.onPrimary)
                .panel(tones.primary)
        } else {
            VStack(spacing: Metric.gap) {
                hero
                PrayerTiles(day: day, next: next)
            }
            .padding(Metric.padding)
            .panel()
        }
    }

    private var hero: some View {
        HStack(spacing: 10) {
            Badge(icon: day.icon(of: next), size: 44)
            VStack(alignment: .leading, spacing: 0) {
                Text("\(day.city) · الصلاة القادمة").font(.caption)
                Text(next.name).font(.title2.bold()).widgetAccentable()
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            VStack(alignment: .trailing, spacing: 0) {
                Text(next.time).font(.title3.bold())
                if day.display != .timetable {
                    // It takes all the width it is offered, which would push the name away.
                    Text(timerInterval: date...max(date, next.date), countsDown: true)
                        .font(.footnote.monospacedDigit())
                        .multilineTextAlignment(.trailing)
                        .frame(maxWidth: 80, alignment: .trailing)
                }
            }
            .fixedSize(horizontal: false, vertical: true)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.6)
        .foregroundStyle(tones.onPrimary)
        .padding(.horizontal, 12)
        .frame(maxHeight: .infinity)
        .ground(tones.primary, in: tileShape)
    }
}

/// The small widget: the prayer as large as it fits, its time and what is left to it.
private struct NextPrayer: View {
    @Environment(\.tones) private var tones
    let day: WidgetDay
    let next: WidgetDay.Prayer
    let date: Date

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 8) {
                Badge(icon: day.icon(of: next), size: 36)
                VStack(alignment: .leading, spacing: 0) {
                    Text("الصلاة القادمة")
                    Text(day.city)
                }
                .font(.caption2)
            }
            Text(next.name)
                .font(.system(size: 34, weight: .bold))
                .widgetAccentable()
                .frame(maxHeight: .infinity)
            Text(next.time).font(.headline)
            if day.display != .timetable {
                Text("بعد \(Text(timerInterval: date...max(date, next.date), countsDown: true))")
                    .font(.subheadline.weight(.semibold).monospacedDigit())
                    .multilineTextAlignment(.center)
                    .foregroundStyle(tones.onAccent)
                    .padding(.horizontal, 8)
                    .frame(maxWidth: .infinity, minHeight: 32)
                    .ground(tones.accent, in: Capsule(), standsOut: true)
                    .padding(.top, 6)
            }
        }
        .lineLimit(1)
        .minimumScaleFactor(0.5)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
    }
}

/// The five of the day in connected tiles, the next one in a pill.
private struct PrayerTiles: View {
    @Environment(\.tones) private var tones
    let day: WidgetDay
    let next: WidgetDay.Prayer

    var body: some View {
        HStack(spacing: Metric.gap) {
            // After the last of today the next is the first of tomorrow, in the place of today's.
            let upcoming = day.index(of: next)
            ForEach(Array(day.prayers.enumerated()), id: \.offset) { index, prayer in
                if index == upcoming {
                    words(next)
                        // Away from the round ends.
                        .padding(.horizontal, 3)
                        .foregroundStyle(tones.onAccent)
                        .ground(tones.accent, in: Capsule(), standsOut: true)
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel("الصلاة القادمة: \(next.name) \(next.time)")
                } else {
                    words(prayer)
                        .ground(tones.tile, in: ConnectedTile(first: index == 0, last: index == day.prayers.count - 1))
                        .accessibilityElement(children: .combine)
                }
            }
        }
        .lineLimit(1)
        .minimumScaleFactor(0.6)
    }

    private func words(_ prayer: WidgetDay.Prayer) -> some View {
        VStack(spacing: 2) {
            Text(prayer.name).font(.caption)
            Text(prayer.time).font(.footnote.bold())
        }
        .padding(.horizontal, 5)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

private extension WidgetDay {
    /// The place of `prayer` among the five: the first for tomorrow's, which comes after the last of today.
    func index(of prayer: Prayer) -> Int { prayers.firstIndex { $0.date == prayer.date } ?? 0 }

    /// The sun or the moon as it stands at `prayer`.
    func icon(of prayer: Prayer) -> Image {
        let symbols = ["sunrise.fill", "sun.max.fill", "sun.min.fill", "sunset.fill", "moon.stars.fill"]
        return Image(systemName: symbols[min(index(of: prayer), symbols.count - 1)])
    }
}
