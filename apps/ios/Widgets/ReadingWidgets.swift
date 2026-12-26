import SwiftUI
import UIKit
import WidgetKit

/// «الفواصل»: the bookmark placed last, or up to four of them, each leading to its own ayah.
enum BookmarksFace: WidgetFace {
    static let kind = ReadingStore.Kind.bookmarks.rawValue
    static let title = "الفواصل"
    static let detail = "عُد إلى آيات فواصلك من الشاشة الرئيسية"
    static let families: [WidgetFamily] = [.systemSmall, .systemMedium]
    static var provider: BookmarksProvider { BookmarksProvider() }

    static func name(in family: WidgetFamily) -> WidgetName { .bookmarks }
    static func card(_ entry: BookmarksProvider.Entry) -> some View { BookmarksCard(cards: entry.cards) }
}

/// «ورد الحفظ»: how much of today's portion of «حفظي» is done, and what to recite next. Its kind stays «wird», so
/// that the widgets placed before «وردي» (`DailyWirdFace`) existed stay in place.
enum WirdFace: WidgetFace {
    static let kind = ReadingStore.Kind.wird.rawValue
    static let title = "ورد الحفظ"
    static let detail = "تقدّمك في ورد الحفظ والمراجعة وما يليه"
    static let families: [WidgetFamily] = [.systemSmall, .systemMedium]
    static var provider: WirdProvider { WirdProvider() }

    static func name(in family: WidgetFamily) -> WidgetName { .wird }
    static func card(_ entry: WirdProvider.Entry) -> some View { WirdCard(plan: entry.plan) }
}

/// «آية اليوم», in the mushaf's own font.
enum AyahFace: WidgetFace {
    static let kind = ReadingStore.Kind.ayah.rawValue
    static let title = "آية اليوم"
    static let detail = "آية تتجدّد كل يوم، واضغط لتفتحها في المصحف"
    static let families: [WidgetFamily] = [.systemSmall, .systemMedium]
    static var provider: AyahProvider { AyahProvider() }

    static func name(in family: WidgetFamily) -> WidgetName { .ayah }
    static func card(_ entry: AyahProvider.Entry) -> some View { AyahCard(entry: entry) }
}

// MARK: - Timelines

struct BookmarksProvider: TimelineProvider {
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

struct WirdProvider: TimelineProvider {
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

struct AyahProvider: TimelineProvider {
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
            if let cards {
                if let last = cards.first {
                    if family == .systemSmall {
                        BookmarkTile(card: last, large: true).padding(Metric.padding)
                    } else {
                        rows(Array(cards.prefix(4))).padding(Metric.padding)
                    }
                } else {
                    Message(text: "ضع فاصلًا على آية لتعود إليها من هنا", symbol: "bookmark.fill")
                }
            } else {
                OpenAppCard()
            }
        }
        // The small widget is one target; in the medium one each bookmark's own link goes before this one.
        .panel(opens: cards?.first.flatMap { ReadingRoute.url($0.link) })
    }

    /// One or two have a row each; three or four share two rows, read from the right, an odd one alone in the last.
    private func rows(_ cards: [SavedBookmark]) -> some View {
        let columns = cards.count > 2 ? 2 : 1
        return VStack(spacing: Metric.gap) {
            ForEach(Array(stride(from: 0, to: cards.count, by: columns)), id: \.self) { start in
                HStack(spacing: Metric.gap) {
                    ForEach(start..<min(start + columns, cards.count), id: \.self) { index in
                        if let url = ReadingRoute.url(cards[index].link) {
                            Link(destination: url) { BookmarkTile(card: cards[index], large: cards.count == 1) }
                        }
                    }
                }
            }
        }
    }
}

/// The bookmark on a cookie in its own colour, over its name and its ayah where it has the widget to itself, or
/// beside them.
private struct BookmarkTile: View {
    @Environment(\.tones) private var tones
    let card: SavedBookmark
    let large: Bool

    var body: some View {
        let swatch = card.swatch(in: tones)
        let layout = large
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 6)) : AnyLayout(HStackLayout(spacing: 8))
        layout {
            Badge(
                icon: Image(systemName: "bookmark.fill"), size: large ? 52 : 38, color: swatch.soft,
                onColor: swatch.tint
            )
            if large { Spacer(minLength: 0) }
            VStack(alignment: .leading, spacing: 1) {
                Text(card.title).font(large ? .headline : .subheadline.weight(.semibold))
                Text(card.reference)
                    .font(large ? .subheadline : .caption)
                    .foregroundStyle(tones.secondaryText)
            }
            .lineLimit(1)
            .minimumScaleFactor(0.6)
        }
        .padding(large ? 12 : 8)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .foregroundStyle(tones.text)
        .ground(tones.tile, in: tileShape)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

private struct WirdCard: View {
    @Environment(\.tones) private var tones
    @Environment(\.westernDigits) private var western
    @Environment(\.widgetFamily) private var family
    let plan: WirdProvider.Plan

    var body: some View {
        Group {
            switch plan {
            case .unknown: OpenAppCard()
            case .none: Message(text: "افتح «حفظي» ليُحسب لك ورد كل يوم", symbol: "book.fill")
            case .day(let day): portion(day)
            }
        }
        .panel(opens: ReadingRoute.url("daily"))
    }

    /// The ring with the pages done, or the book on a day with nothing to count, and what is next in a tile of its own.
    private func portion(_ day: SavedWird) -> some View {
        let counted = day.total > 0
        let spoken = "\(day.done.digits(western: western)) من \(day.total.digits(western: western))"
        let small = family == .systemSmall
        let head = small ? AnyLayout(VStackLayout(spacing: 6)) : AnyLayout(HStackLayout(spacing: 12))
        return VStack(spacing: Metric.gap) {
            head {
                if counted {
                    WavyRing(
                        progress: Double(day.done) / Double(day.total),
                        number: "\(day.done.digits(western: western))/\(day.total.digits(western: western))",
                        spoken: "ورد الحفظ، أتممت \(spoken)"
                    )
                } else {
                    Badge(icon: Image(systemName: "book.fill"), size: small ? 48 : 56)
                }
                // A small ring has no room for the name and says it to a screen reader; the book alone names nothing.
                if !small || !counted {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("ورد الحفظ").font(.title3.bold())
                        if counted { Text(spoken).font(.subheadline).foregroundStyle(tones.secondaryText) }
                    }
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                    .frame(maxWidth: small ? nil : .infinity, alignment: .leading)
                }
            }
            .padding(4)
            .frame(maxHeight: .infinity)
            Text(day.detail.digits(western: western))
                .font(.footnote.weight(.semibold))
                .lineLimit(2)
                .minimumScaleFactor(0.6)
                .foregroundStyle(tones.onPrimary)
                .padding(.horizontal, 12)
                .frame(maxWidth: .infinity, minHeight: 40, maxHeight: 40, alignment: .leading)
                .ground(tones.primary, in: tileShape)
        }
        .padding(Metric.padding)
    }
}

private struct AyahCard: View {
    @Environment(\.tones) private var tones
    @Environment(\.widgetFamily) private var family
    let entry: AyahProvider.Entry

    var body: some View {
        Group {
            if let ayah = entry.ayah, let picture = entry.picture {
                VStack(spacing: 2) {
                    header(ayah.reference)
                    // A template, so that the text takes the colour of the theme and of a tinted home screen.
                    Image(uiImage: picture)
                        .renderingMode(.template)
                        .resizable()
                        .scaledToFit()
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .accessibilityLabel(ayah.text)
                }
                .padding(10)
            } else {
                OpenAppCard()
            }
        }
        .panel(opens: entry.ayah.flatMap { ReadingRoute.url($0.link) })
    }

    /// The small widget has no room for the name and the ayah's place beside each other.
    private func header(_ reference: String) -> some View {
        HStack(spacing: 8) {
            Badge(icon: Image(systemName: "book.fill"), size: 32)
            if family == .systemSmall {
                VStack(alignment: .leading, spacing: 0) {
                    Text("آية اليوم").font(.caption.bold())
                    Text(reference).font(.caption2).foregroundStyle(tones.secondaryText)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                Text("آية اليوم").font(.subheadline.bold()).frame(maxWidth: .infinity, alignment: .leading)
                Text(reference)
                    .font(.caption)
                    .foregroundStyle(tones.onSecondary)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 5)
                    .ground(tones.secondary, in: Capsule())
            }
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .frame(height: 32)
    }
}

private extension SavedBookmark {
    /// The app's own swatches (Colors.kt), and the grounds the Android widget gives them.
    func swatch(in tones: Tones) -> (tint: Color, soft: Color) {
        switch color {
        case "yellow": (tones.color(light: 0xD6A219, dark: 0xFFC600), tones.color(light: 0xFFF1B8, dark: 0x433C22))
        case "green": (tones.color(light: 0x439E26, dark: 0x62BA46), tones.color(light: 0xDBEBD3, dark: 0x203B1E))
        case "blue": (tones.color(light: 0x0085CC, dark: 0x09A8FF), tones.color(light: 0xD5EAF5, dark: 0x213845))
        case "orange": (tones.color(light: 0xDB6913, dark: 0xF7821B), tones.color(light: 0xFFE1BF, dark: 0x423220))
        case "purple": (tones.color(light: 0x942297, dark: 0xA550A6), tones.color(light: 0xF7DFEE, dark: 0x422E3E))
        default: (tones.color(light: 0xC5262A, dark: 0xFF5257), tones.color(light: 0xFEDFD8, dark: 0x452F2A))
        }
    }
}
