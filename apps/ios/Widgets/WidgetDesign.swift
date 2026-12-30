import SwiftUI
import UIKit
import WidgetKit

// The look the home-screen widgets share with the Android ones: a panel, connected tiles on it, a pill for what is
// next and cookies for the icons. The sizes are those of `apps/android/src/main/res`.

/// The colours of a widget by role, from its look: those of a theme of the app, by day and by night. iOS tints a widget
/// itself (`Ground`).
struct Tones {
    let style: WidgetStyle

    var panel: Color { role("panel") }
    var tile: Color { role("tile") }
    var text: Color { role("text") }
    var secondaryText: Color { role("secondaryText") }
    var accent: Color { role("accent") }
    var onAccent: Color { role("onAccent") }
    var track: Color { role("track") }
    var primary: Color { role("primary") }
    var onPrimary: Color { role("onPrimary") }
    var secondary: Color { role("secondary") }
    var onSecondary: Color { role("onSecondary") }
    var tertiary: Color { role("tertiary") }
    var onTertiary: Color { role("onTertiary") }

    /// A colour that is not of the theme, light or dark as the rest of the widget is.
    func color(light: Int, dark: Int) -> Color {
        Color(light: style.shade == .dark ? dark : light, dark: style.shade == .light ? light : dark)
    }

    private func role(_ name: String) -> Color {
        Color(
            light: style.light[name] ?? SavedLooks.greens.light[name] ?? 0,
            dark: style.dark[name] ?? SavedLooks.greens.dark[name] ?? 0
        )
    }
}

/// The player before its first recitation, dark in both themes as a cover is.
enum PlayerTone {
    static let ground = Color(light: 0x0E3B2C, dark: 0x0E3B2C)
    static let soft = Color(light: 0x2E8B67, dark: 0x2E8B67)
}

extension EnvironmentValues {
    /// Set once for a widget, by `look`.
    @Entry var tones = Tones(style: SavedLooks.none.style(of: .prayer, common: false))
    @Entry var westernDigits = false
    /// The wird this copy of «ورد واحد» is for; nil for the next still to read.
    @Entry var pinnedWird: String?
}

/// Gives a widget its look: the colours and the digits its parts read from the environment.
private struct Look: ViewModifier {
    @Environment(\.widgetFamily) private var family
    let name: (WidgetFamily) -> WidgetName
    let choice: WidgetChoice

    func body(content: Content) -> some View {
        let style = SavedLooks.load().style(of: name(family), choice: choice, common: TasbihStore.westernDigits)
        content
            .environment(\.tones, Tones(style: style))
            .environment(\.westernDigits, style.western)
            .environment(\.pinnedWird, choice.wird)
            .arabicReminder(westernDigits: style.western)
    }
}

extension View {
    /// `choice` is what the reader chose for this copy alone.
    func look(
        _ choice: WidgetChoice = .init(),
        of name: @escaping (WidgetFamily) -> WidgetName
    ) -> some View {
        modifier(Look(name: name, choice: choice))
    }
}

extension Color {
    init(light: Int, dark: Int) {
        self.init(uiColor: UIColor { UIColor(rgb: $0.userInterfaceStyle == .dark ? dark : light) })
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

enum Metric {
    /// Around the tiles of a panel, and around text that stands on the panel itself.
    static let padding: CGFloat = 8
    static let textPadding: CGFloat = 14
    /// Between two tiles, where the corners that meet are small, as in Material 3's connected groups.
    static let gap: CGFloat = 4
    static let joint: CGFloat = 6
    /// The corners of a tile at the edge of the panel, which follow those of the widget.
    static let corner: CGFloat = 16
}

// MARK: - Shapes

/// The cookie of Material 3 Expressive: a circle with soft lobes, eight as the rub' mark has points.
struct Cookie: Shape {
    private static let lobes = 8.0

    func path(in rect: CGRect) -> Path {
        let side = min(rect.width, rect.height)
        let steps = 180
        var path = Path()
        for step in 0..<steps {
            let angle = 2 * Double.pi * Double(step) / Double(steps)
            let radius = side / 2 * (0.93 + 0.07 * cos(angle * Self.lobes))
            let point = CGPoint(x: rect.midX + radius * sin(angle), y: rect.midY - radius * cos(angle))
            if step == 0 { path.move(to: point) } else { path.addLine(to: point) }
        }
        path.closeSubpath()
        return path
    }
}

/// A tile of a row of connected ones: large corners at the ends of the row, small ones where two meet. The row starts
/// at the right. The corners are those of the left and the right side, since no shape is mirrored before iOS 17.
struct ConnectedTile: Shape {
    let first: Bool
    let last: Bool
    @available(iOSApplicationExtension 17.0, *)
    var layoutDirectionBehavior: LayoutDirectionBehavior { .fixed }

    func path(in rect: CGRect) -> Path {
        let right = first ? Metric.corner : Metric.joint
        let left = last ? Metric.corner : Metric.joint
        return UnevenRoundedRectangle(
            topLeadingRadius: left, bottomLeadingRadius: left, bottomTrailingRadius: right, topTrailingRadius: right,
            style: .continuous
        )
        .path(in: rect)
    }
}

let tileShape = RoundedRectangle(cornerRadius: Metric.corner, style: .continuous)

// MARK: - Grounds

/// Fills `shape` behind the content. A tinted or clear Home Screen paints everything one colour and keeps only how
/// opaque it is, so an opaque ground would hide what stands on it: there it is see-through, more so for a tile than
/// for what `stands out` (a button, the next prayer).
private struct Ground<Outline: Shape>: ViewModifier {
    @Environment(\.widgetRenderingMode) private var rendering
    let color: Color
    let shape: Outline
    let standsOut: Bool

    func body(content: Content) -> some View {
        content.background {
            if rendering == .fullColor {
                shape.fill(color)
            } else {
                shape.fill(.primary.opacity(standsOut ? 0.28 : 0.1))
            }
        }
    }
}

extension View {
    func ground(_ color: Color, in shape: some Shape, standsOut: Bool = false) -> some View {
        modifier(Ground(color: color, shape: shape, standsOut: standsOut))
    }
}

/// What is still to be done of a ring or a round. Painted one colour, only its opacity tells it from what is done.
private struct Remaining: ViewModifier {
    @Environment(\.widgetRenderingMode) private var rendering
    @Environment(\.tones) private var tones

    func body(content: Content) -> some View {
        content.foregroundStyle(tones.track).opacity(rendering == .fullColor ? 1 : 0.3)
    }
}

extension View {
    func remaining() -> some View {
        modifier(Remaining())
    }
}

/// An icon on a cookie. Decoration only: the words beside it say the same.
struct Badge: View {
    @Environment(\.tones) private var tones
    let icon: Image
    let size: CGFloat
    /// The accent of the look without them.
    var color: Color?
    var onColor: Color?

    var body: some View {
        icon
            .resizable()
            .scaledToFit()
            .foregroundStyle(onColor ?? tones.onAccent)
            .padding(size * 0.26)
            .frame(width: size, height: size)
            .ground(color ?? tones.accent, in: Cookie(), standsOut: true)
            .accessibilityHidden(true)
    }
}

// MARK: - Panels

extension View {
    /// The panel of a home-screen widget, `url` for a tap anywhere but on its own buttons and links.
    func panel(_ color: Color? = nil, decor: Color? = nil, opens url: URL? = ReminderRoute.url) -> some View {
        modifier(Panel(color: color, decor: decor, url: url))
    }

    /// A widget does not scroll: past this size its texts would only push one another out.
    func fittedText() -> some View { dynamicTypeSize(...DynamicTypeSize.xxLarge) }

    /// Counts and countdowns take their digits from the locale; the mushaf's own are always Arabic-Indic.
    func arabicReminder(westernDigits: Bool) -> some View {
        environment(\.layoutDirection, .rightToLeft)
            .environment(
                \.locale, Locale(identifier: westernDigits ? "ar_JO@numbers=latn" : "ar_JO@numbers=arab")
            )
    }
}

private struct Panel: ViewModifier {
    @Environment(\.tones) private var tones
    /// The panel of the look without one.
    let color: Color?
    let decor: Color?
    let url: URL?

    func body(content: Content) -> some View {
        // The colours are read here: what is set around a widget need not reach into its container's background.
        let background = PanelBackground(color: color ?? tones.panel, decor: decor)
        let card = content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .foregroundStyle(tones.text)
            .fittedText()
        Group {
            if #available(iOSApplicationExtension 17.0, *) {
                card.containerBackground(for: .widget) { background }
            } else {
                card.background(background)
            }
        }
        .widgetURL(url)
    }
}

/// `decor` draws a large cookie over the lower left corner, where a short text leaves room.
private struct PanelBackground: View {
    let color: Color
    let decor: Color?

    var body: some View {
        color.overlay(alignment: .bottomTrailing) {
            if let decor {
                Cookie()
                    .fill(decor.opacity(0.07))
                    .frame(width: 130, height: 130)
                    // Towards the trailing edge, which a right-to-left layout has on the left.
                    .offset(x: 40, y: 46)
            }
        }
        .environment(\.layoutDirection, .rightToLeft)
    }
}

/// A sentence alone in the panel, for a widget that has nothing else to show.
struct Message: View {
    let text: String
    let symbol: String

    var body: some View {
        VStack(spacing: 8) {
            Badge(icon: Image(systemName: symbol), size: 44)
            Text(text)
                .font(.subheadline.weight(.semibold))
                .minimumScaleFactor(0.6)
                .multilineTextAlignment(.center)
        }
        .padding(Metric.textPadding)
    }
}

/// Before the app first ran, or once the days it wrote are over.
struct OpenAppCard: View {
    static let text = "افتح آي وبيان لتحديث الأداة"

    var body: some View {
        Message(text: Self.text, symbol: "book.closed.fill")
    }
}
