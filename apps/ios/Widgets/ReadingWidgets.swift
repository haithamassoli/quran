import SwiftUI
import UIKit
import WidgetKit

/// «الفواصل»: the bookmark placed last, or up to four of them, each leading to its own ayah.
struct BookmarksWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: ReadingStore.Kind.bookmarks.rawValue, provider: BookmarksProvider()) { entry in
            BookmarksCard(cards: entry.cards)
        }
        .configurationDisplayName("الفواصل")
        .description("عُد إلى آيات فواصلك من الشاشة الرئيسية")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}

/// «ورد الحفظ»: how much of today's portion of «حفظي» is done, and what to recite next. Its kind stays «wird», so
/// that the widgets placed before «وردي» (`DailyWirdWidget`) existed stay in place.
struct WirdWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: ReadingStore.Kind.wird.rawValue, provider: WirdProvider()) { entry in
            WirdCard(plan: entry.plan)
        }
        .configurationDisplayName("ورد الحفظ")
        .description("تقدّمك في ورد الحفظ والمراجعة وما يليه")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}

/// «آية اليوم», in the mushaf's own font.
struct AyahWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: ReadingStore.Kind.ayah.rawValue, provider: AyahProvider()) { entry in
            AyahCard(entry: entry)
        }
        .configurationDisplayName("آية اليوم")
        .description("آية تتجدّد كل يوم، واضغط لتفتحها في المصحف")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}

// MARK: - Timelines

private struct BookmarksProvider: TimelineProvider {
    struct Entry: TimelineEntry {
        let date = Date()
        /// `nil` until the app has run with this widget: the reader may have bookmarks it does not know of.
        let cards: [SavedBookmark]?
    }

    func placeholder(in context: Context) -> Entry { Entry(cards: []) }

    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) {
        completion(Entry(cards: ReadingStore.load(.bookmarks)))
    }

    // Bookmarks change only in the app, which reloads the widget.
    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        getSnapshot(in: context) { completion(Timeline(entries: [$0], policy: .never)) }
    }
}

/// How many days a timeline of the plan or the ayah holds before WidgetKit asks for the next ones.
private let timelineDays = 3

private struct WirdProvider: TimelineProvider {
    enum Plan {
        /// The app has not run since this widget exists, or not for longer than the days it wrote.
        case unknown
        case none
        case day(SavedWird)
    }

    struct Entry: TimelineEntry {
        let date: Date
        let plan: Plan
    }

    func placeholder(in context: Context) -> Entry { Entry(date: .now, plan: .none) }

    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) {
        completion(entry(at: .now, ReadingStore.load(.wird)))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        let days: [SavedWird]? = ReadingStore.load(.wird)
        let entries = LocalDay.starts(from: .now, count: timelineDays).map { entry(at: $0, days) }
        completion(Timeline(entries: entries, policy: .atEnd))
    }

    private func entry(at date: Date, _ days: [SavedWird]?) -> Entry {
        guard let days else { return Entry(date: date, plan: .unknown) }
        guard !days.isEmpty else { return Entry(date: date, plan: .none) }
        let today = LocalDay.number(of: date)
        return Entry(date: date, plan: days.first { $0.day == today }.map(Plan.day) ?? .unknown)
    }
}

private struct AyahProvider: TimelineProvider {
    struct Entry: TimelineEntry {
        let date: Date
        let ayah: SavedAyah?
        let picture: UIImage?
    }

    func placeholder(in context: Context) -> Entry { Entry(date: .now, ayah: nil, picture: nil) }

    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) {
        completion(entry(at: .now, ReadingStore.load(.ayah), context.family))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        let saved: SavedAyahs? = ReadingStore.load(.ayah)
        let entries = LocalDay.starts(from: .now, count: timelineDays).map { entry(at: $0, saved, context.family) }
        completion(Timeline(entries: entries, policy: .atEnd))
    }

    private func entry(at date: Date, _ saved: SavedAyahs?, _ family: WidgetFamily) -> Entry {
        guard let saved, let index = saved.index(on: LocalDay.number(of: date)) else {
            return Entry(date: date, ayah: nil, picture: nil)
        }
        let shape: ReadingStore.Shape = family == .systemSmall ? .small : .medium
        let picture = ReadingStore.picture(index, shape, edition: saved.edition)
            .flatMap { UIImage(contentsOfFile: $0.path) }
        return Entry(date: date, ayah: saved.ayahs[index], picture: picture)
    }
}

// MARK: - Cards

private struct BookmarksCard: View {
    @Environment(\.widgetFamily) private var family
    let cards: [SavedBookmark]?

    var body: some View {
        Group {
            if let cards { placed(cards) } else { OpenAppCard() }
        }
        // The small widget is one target; in the medium one each bookmark's own link goes before this one.
        .reminderCard(opens: cards?.first.flatMap { ReadingRoute.url($0.link) })
    }

    private func placed(_ cards: [SavedBookmark]) -> some View {
        VStack(spacing: 8) {
            WidgetLabel(title: "الفواصل", symbol: "bookmark")
            if let last = cards.first {
                if family == .systemSmall { LastBookmark(card: last) } else { grid(cards) }
            } else {
                Text("ضع فاصلًا على آية لتعود إليها من هنا")
                    .font(.headline)
                    .minimumScaleFactor(0.7)
                    .multilineTextAlignment(.center)
                    .frame(maxHeight: .infinity)
            }
        }
    }

    /// One or two have a row each; three or four share two rows, read from the right.
    private func grid(_ cards: [SavedBookmark]) -> some View {
        let shown = Array(cards.prefix(4))
        let columns = shown.count > 2 ? 2 : 1
        return VStack(spacing: 8) {
            ForEach(0..<(shown.count + columns - 1) / columns, id: \.self) { row in
                HStack(spacing: 12) {
                    ForEach(0..<columns, id: \.self) { column in
                        let index = row * columns + column
                        if index < shown.count {
                            BookmarkRow(card: shown[index])
                        } else {
                            Color.clear
                        }
                    }
                }
            }
        }
        .frame(maxHeight: .infinity)
    }
}

private struct LastBookmark: View {
    let card: SavedBookmark

    var body: some View {
        VStack(spacing: 4) {
            Image(systemName: "bookmark.fill")
                .font(.title)
                .foregroundStyle(card.tint)
                .accessibilityHidden(true)
            Text(card.title).font(.headline)
            Text(card.reference).font(.subheadline).foregroundStyle(.secondary)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .frame(maxHeight: .infinity)
    }
}

private struct BookmarkRow: View {
    let card: SavedBookmark

    var body: some View {
        if let url = ReadingRoute.url(card.link) {
            Link(destination: url) {
                HStack(spacing: 8) {
                    Image(systemName: "bookmark.fill")
                        .font(.title3)
                        .foregroundStyle(card.tint)
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(card.title).font(.subheadline.weight(.semibold))
                        Text(card.reference).font(.caption).foregroundStyle(.secondary)
                    }
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                    Spacer(minLength: 0)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .contentShape(Rectangle())
            }
        }
    }
}

private struct WirdCard: View {
    @Environment(\.widgetFamily) private var family
    let plan: WirdProvider.Plan

    var body: some View {
        Group {
            switch plan {
            case .unknown: OpenAppCard()
            case .none: words("افتح «حفظي» ليُحسب لك ورد كل يوم", ring: nil)
            case .day(let day): words(day.detail, ring: day.total > 0 ? day : nil)
            }
        }
        .reminderCard(opens: ReadingRoute.url("daily"))
    }

    @ViewBuilder
    private func words(_ detail: String, ring: SavedWird?) -> some View {
        if family == .systemSmall {
            VStack(spacing: 4) {
                label
                VStack(spacing: 6) {
                    mark(ring, line: 6).frame(maxWidth: 64, maxHeight: 64)
                    Text(detail).font(.caption).lineLimit(2).minimumScaleFactor(0.75).multilineTextAlignment(.center)
                }
                .frame(maxHeight: .infinity)
            }
        } else {
            HStack(spacing: 16) {
                mark(ring, line: 8).frame(maxWidth: 88, maxHeight: 88)
                VStack(alignment: .leading, spacing: 4) {
                    label
                    Text(detail).font(.headline).lineLimit(3).minimumScaleFactor(0.75)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }

    private var label: some View { WidgetLabel(title: "ورد الحفظ", symbol: "calendar") }

    @ViewBuilder
    private func mark(_ ring: SavedWird?, line: CGFloat) -> some View {
        if let ring {
            Ring(day: ring, line: line)
        } else {
            Image(systemName: "book.closed").font(.title).foregroundStyle(.tint).accessibilityHidden(true)
        }
    }
}

/// Fills clockwise from the top, as the app's own ring does.
private struct Ring: View {
    let day: SavedWird
    let line: CGFloat

    var body: some View {
        ZStack {
            Circle().stroke(.tint.opacity(0.16), lineWidth: line)
            Circle()
                .trim(from: 0, to: CGFloat(day.done) / CGFloat(max(day.total, 1)))
                .stroke(.tint, style: StrokeStyle(lineWidth: line, lineCap: .round))
                .rotationEffect(.degrees(-90))
                .widgetAccentable()
            Text("\(day.done.arabicDigits)/\(day.total.arabicDigits)")
                .font(.headline)
                .minimumScaleFactor(0.6)
                .padding(line * 1.5)
        }
        .padding(line / 2)
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityElement()
        .accessibilityLabel("أتممت \(day.done.arabicDigits) من \(day.total.arabicDigits)")
    }
}

private struct AyahCard: View {
    let entry: AyahProvider.Entry

    var body: some View {
        Group {
            if let ayah = entry.ayah, let picture = entry.picture {
                VStack(spacing: 4) {
                    WidgetLabel(title: "آية اليوم", symbol: "book")
                    // A template, so that the text takes the colour of the theme and of a tinted home screen.
                    Image(uiImage: picture)
                        .renderingMode(.template)
                        .resizable()
                        .scaledToFit()
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .accessibilityLabel(ayah.text)
                    Text(ayah.reference).font(.caption).foregroundStyle(.secondary).lineLimit(1)
                }
            } else {
                OpenAppCard()
            }
        }
        .reminderCard(opens: entry.ayah.flatMap { ReadingRoute.url($0.link) })
    }
}

private extension SavedBookmark {
    /// The app's own swatches (Colors.kt), light and dark.
    var tint: Color {
        let (light, dark) = switch color {
        case "yellow": (0xD6A219, 0xFFC600)
        case "green": (0x439E26, 0x62BA46)
        case "blue": (0x0085CC, 0x09A8FF)
        case "orange": (0xDB6913, 0xF7821B)
        case "purple": (0x942297, 0xA550A6)
        default: (0xC5262A, 0xFF5257)
        }
        return Color(uiColor: UIColor { $0.userInterfaceStyle == .dark ? UIColor(rgb: dark) : UIColor(rgb: light) })
    }
}

private extension UIColor {
    convenience init(rgb: Int) {
        self.init(
            red: CGFloat(rgb >> 16 & 0xFF) / 255,
            green: CGFloat(rgb >> 8 & 0xFF) / 255,
            blue: CGFloat(rgb & 0xFF) / 255,
            alpha: 1
        )
    }
}
