import SwiftUI
import WidgetKit

/// The days of the week from Saturday in connected tiles, read from the right as the week of the app's screen; today
/// in a pill.
struct WeekTiles: View {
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
