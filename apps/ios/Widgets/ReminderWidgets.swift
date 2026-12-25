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
            DailyCard(kind: self, entry: entry).reminderCard()
        }
        .configurationDisplayName(title)
        .description(detail)
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}

private struct DailyCard: View {
    let kind: DailyKind
    let entry: PrayerEntry

    @ViewBuilder
    var body: some View {
        if let day = entry.today, let next = entry.next {
            if kind == .prayer {
                PrayerCard(day: day, next: next, date: entry.date)
            } else {
                VStack(spacing: 6) {
                    WidgetLabel(title: kind.title, symbol: kind == .dhikr ? "sparkles" : "moon.stars")
                    Text(kind == .dhikr ? day.dhikr : day.dua)
                        .font(.headline)
                        .minimumScaleFactor(0.65)
                        .multilineTextAlignment(.center)
                }
            }
        } else {
            OpenAppCard()
        }
    }
}

/// Before the app first ran, or once the days it wrote are over.
struct OpenAppCard: View {
    var body: some View {
        VStack(spacing: 6) {
            Image(systemName: "book.closed")
            Text("افتح آي وبيان لتحديث الأداة")
                .font(.subheadline)
                .multilineTextAlignment(.center)
        }
    }
}

/// The widget's own name over what it shows.
struct WidgetLabel: View {
    let title: String
    let symbol: String

    var body: some View {
        Label(title, systemImage: symbol)
            .font(.caption.weight(.semibold))
            .foregroundStyle(.secondary)
            .lineLimit(1)
    }
}

private struct PrayerCard: View {
    @Environment(\.widgetFamily) private var family
    let day: WidgetDay
    let next: WidgetDay.Prayer
    let date: Date

    var body: some View {
        VStack(spacing: 5) {
            HStack {
                Label(day.city, systemImage: "mappin")
                if family != .systemSmall {
                    Spacer()
                    Text("الصلاة القادمة")
                }
            }
            .foregroundStyle(.secondary)
            .font(.caption.weight(.medium))
            HStack {
                Text(next.name)
                Text(next.time)
            }
            .font(.title3.bold())
            .widgetAccentable()
            if day.display != .timetable {
                Text(timerInterval: date...max(date, next.date), countsDown: true)
                    .font(.subheadline.monospacedDigit())
                    .multilineTextAlignment(.center)
            }
            if family != .systemSmall {
                Divider()
                HStack(spacing: 2) {
                    ForEach(day.prayers, id: \.name) { prayer in
                        VStack(spacing: 1) {
                            Text(prayer.name)
                            Text(prayer.time)
                        }
                        .font(.caption.weight(prayer.date == next.date ? .bold : .regular))
                        .frame(maxWidth: .infinity)
                        .background(.primary.opacity(prayer.date == next.date ? 0.1 : 0), in: Capsule())
                    }
                }
            }
        }
        .lineLimit(1)
        .minimumScaleFactor(0.75)
    }
}

extension View {
    func reminderCard(opens url: URL? = ReminderRoute.url) -> some View {
        frame(maxWidth: .infinity, maxHeight: .infinity)
            .reminderBackground()
            .widgetURL(url)
            .arabicReminder()
    }

    func arabicReminder(westernDigits: Bool = TasbihStore.westernDigits) -> some View {
        environment(\.layoutDirection, .rightToLeft)
            .environment(
                \.locale, Locale(identifier: westernDigits ? "ar_JO@numbers=latn" : "ar_JO@numbers=arab")
            )
    }

    @ViewBuilder
    private func reminderBackground() -> some View {
        if #available(iOSApplicationExtension 17.0, *) {
            containerBackground(for: .widget) { CardBackground() }
        } else {
            padding(12).background(CardBackground())
        }
    }
}

private struct CardBackground: View {
    var body: some View {
        ZStack(alignment: .topLeading) {
            Color(uiColor: .secondarySystemBackground)
            Image(systemName: "seal")
                .font(.system(size: 100))
                .opacity(0.045)
                .offset(x: 25, y: -22)
        }
    }
}
