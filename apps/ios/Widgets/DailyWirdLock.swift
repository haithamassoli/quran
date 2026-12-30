import SwiftUI
import WidgetKit

extension WirdShown {
    /// «تمّ ١ من ٤», and only «٤ أوراد» while none is done: an Arabic zero looks like a dot. Nothing on a day with open
    /// wirds alone.
    func count(western: Bool) -> String? {
        if isDone { return finished }
        let all = asked.digits(western: western)
        return switch (done, asked) {
        case (_, 0): nil
        case (1..., _): "تمّ \(done.digits(western: western)) من \(all)"
        case (_, 1): "ورد واحد"
        case (_, 2): "وردان"
        case (_, 3 ... 10): "\(all) أوراد"
        default: "\(all) وردًا"
        }
    }

    /// «الجمعة: سورة الكهف». During a pause, the wirds it stopped.
    var comes: String? {
        if let next = waiting.first { return "\(next.line): \(next.name)" }
        return note == nil || rows.isEmpty ? nil : rows.map(\.name).joined(separator: "، ")
    }
}

/// The day, or the one wird of the copy. Without buttons: there they would ask to unlock the phone first.
@available(iOSApplicationExtension 17.0, *)
struct WirdOnLock: View {
    @Environment(\.westernDigits) private var western
    @Environment(\.widgetFamily) private var family
    let plan: DailyWirdProvider.Plan
    let shown: WirdShown?
    /// The wird the reader chose for this copy.
    let row: WirdRow?

    var body: some View {
        switch (plan, family) {
        case (.none, .accessoryInline):
            Text("ابدأ وردك")
        case (.none, _):
            VStack(spacing: 2) {
                Image(systemName: "book").font(.title3)
                Text("ابدأ وردك").font(.caption).minimumScaleFactor(0.7)
            }
        case (.unknown, _):
            Image(systemName: "book.closed").font(.title3).accessibilityLabel(OpenAppCard.text)
        case (.day, .accessoryCircular): circle
        case (.day, .accessoryInline): Text(inline)
        case (.day, _): lines
        }
    }

    /// What was done of the day in a word: «تمّ ١ من ٤», «أتممت وردك», «يوم راحة».
    private var said: String? { shown?.note ?? shown?.count(western: western) }

    private var inline: String {
        if let row { return "\(row.name) · \(row.line)" }
        return "وردي · \(said ?? shown?.next?.line ?? "")"
    }

    private var circle: some View {
        let done = row?.isDone ?? shown?.isDone ?? false
        let number = row.map { $0.isSurah ? "" : $0.value.digits(western: western) }
            ?? shown.map { $0.asked > 0 ? $0.done.digits(western: western) : "" } ?? ""
        return Gauge(value: row?.progress ?? shown?.share ?? 0) {
            Text("وردي")
        } currentValueLabel: {
            if done {
                Image(systemName: "checkmark")
            } else if number.isEmpty || shown?.note != nil {
                Image(systemName: "book")
            } else {
                Text(number)
            }
        }
        .gaugeStyle(.accessoryCircularCapacity)
        .accessibilityLabel(row.map { "\($0.name): \($0.line)" } ?? "وردي: \(said ?? "")")
    }

    private var lines: some View {
        VStack(alignment: .leading, spacing: 1) {
            Text(title).font(.headline).widgetAccentable()
            if let row {
                Text(row.line).font(.subheadline)
                ProgressView(value: row.progress)
            } else if let next = shown?.note == nil ? shown?.next : nil {
                Text(verbatim: "التالي: \(next.name)").font(.subheadline)
                Text(next.line).font(.subheadline).foregroundStyle(.secondary)
            } else if let comes = shown?.comes {
                Text(comes).font(.subheadline)
            }
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var title: String {
        if let row { return row.name }
        return said.map { "وردي: \($0)" } ?? "وردي"
    }
}
