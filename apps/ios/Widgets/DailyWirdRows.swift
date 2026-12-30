import SwiftUI
import WidgetKit

// The rows of «وردي» and their buttons. A widget is as high as its place on the phone says, less on its side and on an
// iPad, and its text as large as the reader's: a list offers its rows from most to least and `ViewThatFits` takes the
// first that is whole.

extension WirdRow {
    /// Goes on reading it. A wird that waits, or that the reader paused, opens «وردي».
    var url: URL? {
        ReadingRoute.url(id.isEmpty || state == .waiting || state == .paused ? "wird" : "wird-go:\(id)")
    }

    /// What its button does, or with `back` the one that takes it back.
    func spoken(back: Bool) -> String {
        if isSurah { return back ? "ألغِ علامة \(name)" : "علّم \(name) مقروءة" }
        let units = back ? min(step, byHand) : step
        let words = tap == WirdTaps.pages ? ("صفحة", "صفحتين", "صفحات") : ("دقيقة", "دقيقتين", "دقائق")
        let amount = switch units {
        case 1: words.0
        case 2: words.1
        case 3...10: "\(units) \(words.2)"
        default: "\(units) \(words.0)"
        }
        return back ? "احذف \(amount) من \(name)" : "أضف \(amount) إلى \(name)"
    }

    /// Whether a − takes a step back. The check of a surah does so itself.
    var takesBack: Bool { counts && !isSurah && byHand > 0 }
    var isMarked: Bool { isSurah && isDone }
}

// MARK: - Rows

/// As many of `rows` as there is room for, two lines each or one. What is left out is in the count above them.
@available(iOSApplicationExtension 17.0, *)
struct WirdRows: View {
    let rows: [WirdRow]
    let most: Int

    var body: some View {
        ViewThatFits(in: .vertical) {
            ForEach((1...max(1, min(most, rows.count))).reversed(), id: \.self) { count in
                RowStack(rows: Array(rows.prefix(count)), compact: false)
                RowStack(rows: Array(rows.prefix(count)), compact: true)
            }
        }
    }
}

@available(iOSApplicationExtension 17.0, *)
struct RowStack: View {
    @Environment(\.tones) private var tones
    let rows: [WirdRow]
    let compact: Bool

    var body: some View {
        VStack(spacing: 0) {
            ForEach(rows) { row in
                if row.id != rows.first?.id { Rectangle().frame(height: 1).remaining().accessibilityHidden(true) }
                WirdLine(row: row, compact: compact).frame(maxHeight: 64)
            }
        }
        .frame(maxHeight: .infinity, alignment: .top)
    }
}

/// A wird with its buttons. The rest of the row goes on reading it.
@available(iOSApplicationExtension 17.0, *)
struct WirdLine: View {
    @Environment(\.tones) private var tones
    let row: WirdRow
    let compact: Bool

    var body: some View {
        HStack(spacing: 8) {
            if let url = row.url {
                Link(destination: url) {
                    words
                        .lineLimit(1)
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
                        .contentShape(Rectangle())
                        .accessibilityElement(children: .combine)
                }
            }
            WirdButtons(row: row, width: 48, height: 32)
        }
    }

    @ViewBuilder
    private var words: some View {
        if compact {
            HStack(alignment: .firstTextBaseline, spacing: 6) {
                name.layoutPriority(1)
                line
            }
        } else {
            VStack(alignment: .leading, spacing: 0) {
                name
                line
            }
        }
    }

    private var name: some View { Text(row.name).font(.footnote.weight(.semibold)).minimumScaleFactor(0.8) }

    private var line: some View { PagedLine(row: row, text: row.line).font(.caption2) }
}

/// What was read of a wird, and its pages where they fit beside it.
struct PagedLine: View {
    @Environment(\.tones) private var tones
    @Environment(\.westernDigits) private var western
    let row: WirdRow
    let text: String

    var body: some View {
        ViewThatFits(in: .horizontal) {
            // Verbatim: a localized format sets the two apart from each other, and then from the left.
            if let pages = row.pageRange { Text(verbatim: "\(text) · \(pages.digits(western: western))") }
            Text(text).minimumScaleFactor(0.7)
        }
        .foregroundStyle(tones.secondaryText)
        .lineLimit(1)
    }
}

// MARK: - Buttons

/// The − where something can be taken back, and the button of the wird.
@available(iOSApplicationExtension 17.0, *)
struct WirdButtons: View {
    let row: WirdRow
    let width: CGFloat
    let height: CGFloat

    var body: some View {
        if row.counts {
            if row.takesBack { WirdButton(row: row, back: true, width: 32, height: min(height, 32)) }
            WirdButton(row: row, back: row.isMarked, width: width, height: height)
        }
    }
}

/// A + for an amount and a check for a surah, filled once it is read. It takes presses all over the height it has.
@available(iOSApplicationExtension 17.0, *)
struct WirdButton: View {
    @Environment(\.tones) private var tones
    let row: WirdRow
    let back: Bool
    let width: CGFloat
    let height: CGFloat

    var body: some View {
        // Read in the app it is no mark that a press could take back.
        if row.isMarked && row.byHand == 0 {
            face.accessibilityElement().accessibilityLabel(row.line)
        } else {
            Button(intent: PressWird(row.id, back: back, day: row.day)) { face }
                .buttonStyle(.plain)
                .accessibilityLabel(row.spoken(back: back))
                // The symbol of the check brings "selected" with it, read or not.
                .accessibilityRemoveTraits(row.isMarked ? [] : .isSelected)
        }
    }

    private var face: some View {
        icon
            .frame(width: width)
            .frame(minHeight: min(height, 24), maxHeight: height)
            .background { ground }
            // Between those of two rows, where they fill them.
            .padding(.vertical, 1.5)
            .frame(maxHeight: .infinity)
            .contentShape(Rectangle())
    }

    private var icon: some View {
        let symbol = row.isSurah ? "checkmark" : (back ? "minus" : "plus")
        let quiet = back && !row.isMarked
        let color = quiet ? tones.text : (row.isDone ? tones.onPrimary : filled ? tones.onAccent : tones.accent)
        return Image(systemName: symbol)
            .font(.system(size: quiet ? 13 : max(15, height * 0.42), weight: .bold))
            .foregroundStyle(color)
    }

    /// A surah still to read has an outline: the check says what a press does, not that it was done.
    private var filled: Bool { !row.isSurah || row.isDone }

    @ViewBuilder
    private var ground: some View {
        let shape = Capsule()
        if back && !row.isMarked {
            Color.clear.ground(tones.tile, in: shape)
        } else if filled {
            // Painted one colour, the + of what is done is fainter; the check of a surah then differs by its outline.
            let standsOut = !row.isDone || row.isSurah
            Color.clear.ground(row.isDone ? tones.primary : tones.accent, in: shape, standsOut: standsOut)
        } else {
            shape.strokeBorder(tones.accent, lineWidth: 2).widgetAccentable()
        }
    }
}

/// The way to the ready wirds.
@available(iOSApplicationExtension 17.0, *)
struct AddWird: View {
    @Environment(\.tones) private var tones

    var body: some View {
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
}
