import SwiftUI
import WidgetKit

// How far something went, in the shapes of Material 3 Expressive, with the proportions of the Android widgets
// (`WidgetDrawing.kt`): a wave as far as it went, a gap and a plain track after it.

/// A ring `progress` of the way round, clockwise from the top as the Android one, with a number in it.
struct WavyRing: View {
    @Environment(\.tones) private var tones
    let progress: Double
    /// Shown in the ring and sized to fit the circle, so it does not grow with the reader's text size.
    let number: String
    /// What a screen reader says for the whole ring.
    let spoken: String

    private static let width: CGFloat = 0.08
    private static let gap = 0.042

    var body: some View {
        GeometryReader { space in
            let side = min(space.size.width, space.size.height)
            let done = min(max(progress, 0), 1)
            // The round ends of both strokes reach into the gap, so it is wider than it looks.
            let gap = done > 0 && done < 1 ? Self.gap : 0
            let stroke = StrokeStyle(lineWidth: side * Self.width, lineCap: .round, lineJoin: .round)
            ZStack {
                if done + 2 * gap < 1 {
                    RingArc(start: done + gap, end: 1 - gap).stroke(style: stroke).remaining()
                }
                if done > 0 {
                    RingArc(start: 0, end: done, wave: 0.024).stroke(tones.accent, style: stroke).widgetAccentable()
                }
                RingNumber(text: number, side: side)
            }
            .frame(width: side, height: side)
            .position(x: space.size.width / 2, y: space.size.height / 2)
        }
        .aspectRatio(1, contentMode: .fit)
        .accessibilityElement()
        .accessibilityLabel(spoken)
    }
}

/// A number or a fraction in a ring `side` across, left to right as a fraction is written, whatever stands around it.
struct RingNumber: View {
    let text: String
    let side: CGFloat

    var body: some View {
        // The marks that keep the direction take no room, so they are not counted.
        Text(verbatim: "\u{2066}\(text)\u{2069}")
            .font(.system(size: min(side * 0.32, side * 0.95 / CGFloat(max(text.count, 1))), weight: .bold))
            .lineLimit(1)
            // A count follows the finger: the system's own crossfade shows the old number for a while after a tap.
            .contentTransition(.identity)
    }
}

/// A part of a circle from the fraction `start` to `end` of a turn, clockwise from the top, its radius waving `wave`
/// either side; the lengths are parts of the side.
struct RingArc: Shape {
    let start: Double
    let end: Double
    var wave = 0.0

    /// A clock's hands turn the same way in a right-to-left layout. Before iOS 17 no shape is mirrored.
    @available(iOSApplicationExtension 17.0, *)
    var layoutDirectionBehavior: LayoutDirectionBehavior { .fixed }

    private static let radius = 0.43
    /// A whole number of waves: a full ring meets itself.
    private static let waves = 10.0

    func path(in rect: CGRect) -> Path {
        let side = min(rect.width, rect.height)
        let steps = max(2, Int(240 * (end - start)))
        var path = Path()
        for step in 0...steps {
            let angle = 2 * Double.pi * (start + (end - start) * Double(step) / Double(steps))
            let reach = (Self.radius + wave * cos(Self.waves * angle)) * side
            let point = CGPoint(x: rect.midX + reach * sin(angle), y: rect.midY - reach * cos(angle))
            if step == 0 { path.move(to: point) } else { path.addLine(to: point) }
        }
        return path
    }
}

/// A round of the tasbih: 33 beads, the first `done` of them counted.
struct Beads: View {
    @Environment(\.tones) private var tones
    static let round = 33
    let done: Int

    var body: some View {
        ZStack {
            BeadArc(beads: done..<max(done, Self.round)).remaining()
            BeadArc(beads: 0..<done).fill(tones.accent).widgetAccentable()
        }
        .accessibilityHidden(true)
    }
}

private struct BeadArc: Shape {
    let beads: Range<Int>
    @available(iOSApplicationExtension 17.0, *)
    var layoutDirectionBehavior: LayoutDirectionBehavior { .fixed }

    func path(in rect: CGRect) -> Path {
        let side = min(rect.width, rect.height)
        let bead = side * 3.4 / 120
        var path = Path()
        for index in beads {
            let angle = 2 * Double.pi * Double(index) / Double(Beads.round)
            let center = CGPoint(
                x: rect.midX + side * 53 / 120 * sin(angle), y: rect.midY - side * 53 / 120 * cos(angle)
            )
            path.addEllipse(in: CGRect(x: center.x - bead, y: center.y - bead, width: 2 * bead, height: 2 * bead))
        }
        return path
    }
}

/// How far into the surah the voice is, from the right. The wave lies flat while the voice is off, as Material's does
/// when a player is paused.
struct WavyLine: View {
    let progress: Double
    let moving: Bool

    private static let height: CGFloat = 12
    private static let width: CGFloat = 4.5

    var body: some View {
        GeometryReader { space in
            let stroke = StrokeStyle(lineWidth: Self.width, lineCap: .round, lineJoin: .round)
            let length = space.size.width - Self.width
            let done = length * min(max(progress, 0), 1)
            let rest = done > 0 ? done + 2 * Self.width : 0
            ZStack {
                if rest < length {
                    LineFromRight(start: rest, end: length, wave: 0, inset: Self.width / 2)
                        .stroke(.white.opacity(0.3), style: stroke)
                }
                if done > 0 {
                    let wave = moving ? (Self.height - Self.width) / 2 : 0
                    LineFromRight(start: 0, end: done, wave: wave, inset: Self.width / 2).stroke(.white, style: stroke)
                }
            }
        }
        .frame(height: Self.height)
        .accessibilityHidden(true)
    }
}

/// From `start` to `end`, both counted from the right edge.
private struct LineFromRight: Shape {
    let start: CGFloat
    let end: CGFloat
    let wave: CGFloat
    let inset: CGFloat
    @available(iOSApplicationExtension 17.0, *)
    var layoutDirectionBehavior: LayoutDirectionBehavior { .fixed }

    private static let wavelength: CGFloat = 30

    func path(in rect: CGRect) -> Path {
        let steps = max(2, Int((end - start) / 2))
        var path = Path()
        for step in 0...steps {
            let along = start + (end - start) * CGFloat(step) / CGFloat(steps)
            let height = wave * sin(2 * .pi * along / Self.wavelength)
            let point = CGPoint(x: rect.maxX - inset - along, y: rect.midY + height)
            if step == 0 { path.move(to: point) } else { path.addLine(to: point) }
        }
        return path
    }
}
