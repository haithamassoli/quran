import SwiftUI
import WidgetKit

// The views of «وردي» on the Home Screen: the wirds of the day, or one of them alone. Their rows and buttons are in
// `DailyWirdRows.swift`.

@available(iOSApplicationExtension 17.0, *)
struct DailyWirdCard: View {
    @Environment(\.westernDigits) private var western
    @Environment(\.widgetFamily) private var family
    @Environment(\.widgetContentMargins) private var margins
    @Environment(\.pinnedWird) private var pinned
    let entry: DailyWirdProvider.Entry
    /// Whether it is «ورد واحد».
    var one = false

    var body: some View {
        switch family {
        case .accessoryCircular, .accessoryRectangular, .accessoryInline:
            let row = one ? shown.flatMap { $0.row(pinned) ?? ($0.note == nil ? $0.next : nil) } : nil
            WirdOnLock(plan: entry.plan, shown: shown, row: row)
                // The panels of the Home Screen reach its edges; the Lock Screen keeps the system's margins.
                .padding(margins)
                .containerBackground(for: .widget) { Color.clear }
                .widgetURL(url(of: row))
        default:
            home
        }
    }

    private var shown: WirdShown? {
        guard case let .day(day) = entry.plan else { return nil }
        return day.shown.digits(western: western)
    }

    @ViewBuilder
    private var home: some View {
        switch entry.plan {
        case .unknown: OpenAppCard().panel(opens: ReadingRoute.url("wird"))
        // No wird yet: it leads to the ready ones.
        case .none: Message(text: "ابدأ وردك", symbol: "book").panel(opens: ReadingRoute.url("wird-add"))
        case let .day(day):
            let shown = day.shown.digits(western: western)
            let alone = alone(in: shown, pressed: day.pressed)
            Group {
                if let alone {
                    // The week is of all the wirds: beside one of several it would say something else.
                    let week = shown.rows == [alone] ? day : nil
                    switch family {
                    case .systemSmall: SmallWird(row: alone)
                    case .systemMedium: MediumWird(row: alone, week: week)
                    default: LargeWird(row: alone, week: week)
                    }
                } else if let note = shown.note, one || family == .systemSmall || family == .systemMedium {
                    RestDay(note: note, shown: shown)
                } else if family == .systemSmall {
                    SmallDone(shown: shown)
                } else if one {
                    RingHeader(shown: shown).padding(Metric.textPadding)
                } else if family == .systemMedium {
                    MediumList(shown: shown)
                } else {
                    LargeList(shown: shown, day: day, wide: family == .systemExtraLarge)
                }
            }
            .panel(opens: url(of: alone))
        }
    }

    /// The wird this widget shows alone. For «ورد واحد» the one the reader chose. Without a choice, and in the small
    /// «وردي», the next, or the one pressed a moment ago. In a larger «وردي» that of a day that has one only.
    private func alone(in shown: WirdShown, pressed: String?) -> WirdRow? {
        if one, let row = shown.row(pinned) { return row }
        guard shown.note == nil else { return nil }
        if one || family == .systemSmall { return shown.rows.first { $0.id == pressed } ?? shown.next }
        return shown.rows.count == 1 ? shown.rows.first : nil
    }

    private func url(of row: WirdRow?) -> URL? {
        if case .none = entry.plan { return ReadingRoute.url("wird-add") }
        return row?.url ?? ReadingRoute.url("wird")
    }
}

// MARK: - The day

/// Up to three wirds under the name and how many of them are done.
@available(iOSApplicationExtension 17.0, *)
private struct MediumList: View {
    let shown: WirdShown

    var body: some View {
        VStack(spacing: 2) {
            WirdHeader(shown: shown)
            WirdRows(rows: shown.rows, most: 3)
        }
        .padding(.horizontal, Metric.textPadding)
        .padding(.vertical, Metric.padding)
    }
}

/// All the wirds, the week, and the next one that waits for its day.
@available(iOSApplicationExtension 17.0, *)
private struct LargeList: View {
    @Environment(\.tones) private var tones
    let shown: WirdShown
    let day: DailyWirdProvider.Day
    let wide: Bool

    var body: some View {
        Group {
            if let note = shown.note {
                VStack(spacing: 8) {
                    WirdHeader(shown: shown, large: true)
                    WeekTiles(week: day.week, today: day.place).frame(height: 50)
                    RestDay(note: note, shown: shown).frame(maxHeight: .infinity)
                }
            } else if wide {
                HStack(spacing: 20) {
                    VStack(spacing: 12) {
                        RingHeader(shown: shown).frame(maxHeight: .infinity)
                        WeekTiles(week: day.week, today: day.place).frame(height: 50)
                        footer
                    }
                    WirdRows(rows: shown.rows, most: 8)
                }
            } else {
                // A few leave room for the ring of the day.
                ViewThatFits(in: .vertical) {
                    if shown.rows.count < 4 {
                        VStack(spacing: 8) {
                            RingHeader(shown: shown).frame(height: 84)
                            WeekTiles(week: day.week, today: day.place).frame(height: 50)
                            RowStack(rows: shown.rows, compact: false)
                            footer
                        }
                    }
                    VStack(spacing: 8) {
                        WirdHeader(shown: shown, large: true)
                        WeekTiles(week: day.week, today: day.place).frame(height: 50)
                        WirdRows(rows: shown.rows, most: 8)
                        footer
                    }
                }
            }
        }
        .padding(Metric.textPadding)
    }

    /// What waits for another day, and the way to the ready wirds.
    private var footer: some View {
        HStack(spacing: 12) {
            Text(shown.comes ?? "").foregroundStyle(tones.secondaryText).minimumScaleFactor(0.7)
            Spacer(minLength: 0)
            if let url = ReadingRoute.url("wird-add") {
                Link(destination: url) {
                    Label("أضف وردًا", systemImage: "plus")
                        .labelStyle(.titleAndIcon)
                        .fontWeight(.semibold)
                        .foregroundStyle(tones.accent)
                        .widgetAccentable()
                        .frame(minHeight: 32)
                        .contentShape(Rectangle())
                }
                .fixedSize()
            }
        }
        .font(.caption)
        .lineLimit(1)
    }
}

private struct WirdHeader: View {
    @Environment(\.tones) private var tones
    @Environment(\.westernDigits) private var western
    let shown: WirdShown
    var large = false

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text("وردي").font(large ? .headline : .footnote.bold())
            Spacer(minLength: 0)
            if let count = shown.count(western: western) {
                Text(count).font(large ? .subheadline : .caption).foregroundStyle(tones.secondaryText)
            }
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
    }
}

private struct RingHeader: View {
    @Environment(\.tones) private var tones
    @Environment(\.westernDigits) private var western
    let shown: WirdShown

    var body: some View {
        HStack(spacing: 14) {
            ShareRing(shown: shown).frame(maxHeight: 110)
            VStack(alignment: .leading, spacing: 0) {
                Text("وردي").font(.title3.bold())
                if let count = shown.count(western: western) {
                    Text(count).font(.subheadline).foregroundStyle(tones.secondaryText)
                }
            }
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

/// How much of the day was read, around how many of its wirds are done.
private struct ShareRing: View {
    @Environment(\.westernDigits) private var western
    let shown: WirdShown

    var body: some View {
        WavyRing(
            progress: shown.share, number: shown.asked > 0 ? shown.done.digits(western: western) : "",
            spoken: "وردي: \(shown.count(western: western) ?? "")"
        )
    }
}

/// The small widget once the day is done.
private struct SmallDone: View {
    let shown: WirdShown

    var body: some View {
        VStack(spacing: 4) {
            ShareRing(shown: shown).frame(maxWidth: .infinity, maxHeight: .infinity)
            WirdName(name: "وردي", line: shown.finished).padding(.horizontal, 6).padding(.bottom, 4)
        }
        .padding(Metric.padding)
    }
}

/// A day off or a pause: what it is, and what comes after it.
private struct RestDay: View {
    @Environment(\.tones) private var tones
    let note: String
    let shown: WirdShown

    var body: some View {
        VStack(spacing: 6) {
            Badge(icon: Image(systemName: shown.rows.isEmpty ? "moon.fill" : "pause.fill"), size: 40)
            VStack(spacing: 2) {
                Text(note).font(.subheadline.weight(.semibold))
                if let comes = shown.comes {
                    Text(comes).font(.caption).foregroundStyle(tones.secondaryText)
                }
            }
            .lineLimit(2)
            .minimumScaleFactor(0.7)
            .multilineTextAlignment(.center)
        }
        .padding(Metric.textPadding)
    }
}

// MARK: - One wird

/// The ring over the name and the button.
@available(iOSApplicationExtension 17.0, *)
private struct SmallWird: View {
    let row: WirdRow

    var body: some View {
        VStack(spacing: 4) {
            RowRing(row: row)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                // The corner the ring leaves free: beside the + the name would have no room.
                .overlay(alignment: .topTrailing) {
                    if row.takesBack { WirdButton(row: row, back: true, width: 28, height: 28).frame(height: 36) }
                }
            HStack(spacing: 4) {
                WirdName(name: row.name, line: row.rest).padding(.leading, 6)
                if row.counts { WirdButton(row: row, back: row.isMarked, width: 44, height: 44).frame(height: 44) }
            }
            .frame(minHeight: 44)
        }
        .padding(Metric.padding)
    }
}

/// The ring, the name and the buttons, over the week if it is the only wird.
@available(iOSApplicationExtension 17.0, *)
private struct MediumWird: View {
    let row: WirdRow
    let week: DailyWirdProvider.Day?

    var body: some View {
        VStack(spacing: 6) {
            OneWird(row: row, height: 56).frame(maxHeight: .infinity)
            if let week { WeekTiles(week: week.week, today: week.place).frame(height: 50) }
        }
        .padding(Metric.padding)
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct LargeWird: View {
    let row: WirdRow
    let week: DailyWirdProvider.Day?

    var body: some View {
        VStack(spacing: 12) {
            RowRing(row: row).frame(maxWidth: .infinity, maxHeight: .infinity)
            HStack(spacing: 10) {
                WirdName(name: row.name, line: row.rest, row: row, large: true)
                WirdButtons(row: row, width: 64, height: 48)
            }
            .frame(height: 52)
            if let week { WeekTiles(week: week.week, today: week.place).frame(height: 50) }
        }
        .padding(Metric.textPadding)
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct OneWird: View {
    let row: WirdRow
    let height: CGFloat

    var body: some View {
        HStack(spacing: 12) {
            RowRing(row: row).frame(maxWidth: 104, maxHeight: 104)
            WirdName(name: row.name, line: row.rest, row: row, large: true)
            WirdButtons(row: row, width: 56, height: height)
        }
        .padding(.horizontal, 4)
    }
}

private struct WirdName: View {
    @Environment(\.tones) private var tones
    let name: String
    let line: String
    /// Whose pages stand under the line, where there is room for them.
    var row: WirdRow?
    var large = false

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(name).font(large ? .title3.bold() : .subheadline.bold())
            Group {
                if let row {
                    PagedLine(row: row, text: line)
                } else {
                    Text(line)
                }
            }
            .font(large ? .subheadline : .caption2)
            .foregroundStyle(tones.secondaryText)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.6)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// How much of a wird was read; of a surah, whether it was.
private struct RowRing: View {
    @Environment(\.tones) private var tones
    @Environment(\.westernDigits) private var western
    let row: WirdRow

    var body: some View {
        let numbered = row.state != .waiting && row.state != .paused && (!row.isSurah || (row.value > 0 && !row.isDone))
        WavyRing(
            progress: row.progress, number: numbered ? row.value.digits(western: western) : "",
            spoken: "\(row.name): \(row.line)"
        )
        .overlay {
            if !numbered {
                Image(systemName: row.isDone ? "checkmark" : "book")
                    .resizable()
                    .scaledToFit()
                    .fontWeight(.semibold)
                    .foregroundStyle(tones.accent)
                    .containerRelativeSquare(0.3)
                    .accessibilityHidden(true)
            }
        }
    }
}

private extension View {
    /// `part` of the smaller side of the place it stands in.
    func containerRelativeSquare(_ part: CGFloat) -> some View {
        GeometryReader { space in
            let side = min(space.size.width, space.size.height) * part
            frame(width: side, height: side).position(x: space.size.width / 2, y: space.size.height / 2)
        }
    }
}
