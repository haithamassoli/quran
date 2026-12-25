import SwiftUI
import UIKit
import WidgetKit

// The look the home-screen widgets share with the Android ones: a panel, connected tiles on it, a pill for what is
// next and cookies for the icons. The sizes and the colours are those of `apps/android/src/main/res`.

/// The colour roles, light and dark: the greens Android shows before it takes the colours of the wallpaper
/// (`values/colors.xml`, `values-night/colors.xml`). iOS tints a widget itself (`Ground`).
enum Tone {
    static let panel = Color(light: 0xECF4EE, dark: 0x181F1D)
    static let tile = Color(light: 0xFBFFFC, dark: 0x26302C)
    static let text = Color(light: 0x142D25, dark: 0xF1F7F4)
    static let secondaryText = Color(light: 0x466458, dark: 0xC2D3CC)
    static let accent = Color(light: 0x115E47, dark: 0x91E0BD)
    static let onAccent = Color(light: 0xFFFFFF, dark: 0x003828)
    static let track = Color(light: 0xCFE3D7, dark: 0x3B5148)
    static let primary = Color(light: 0xBFE8D2, dark: 0x1C4D3C)
    static let onPrimary = Color(light: 0x00211A, dark: 0xCDF3E0)
    static let secondary = Color(light: 0xD8EADF, dark: 0x2D453B)
    static let onSecondary = Color(light: 0x142D25, dark: 0xDCEEE3)
    static let tertiary = Color(light: 0xFBE7BE, dark: 0x4A3B12)
    static let onTertiary = Color(light: 0x3A2B00, dark: 0xFBE7BE)
    /// The player before its first recitation, dark in both themes as a cover is.
    static let player = Color(light: 0x0E3B2C, dark: 0x0E3B2C)
    static let playerSoft = Color(light: 0x2E8B67, dark: 0x2E8B67)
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

    func body(content: Content) -> some View {
        content.foregroundStyle(Tone.track).opacity(rendering == .fullColor ? 1 : 0.3)
    }
}

extension View {
    func remaining() -> some View {
        modifier(Remaining())
    }
}

/// An icon on a cookie. Decoration only: the words beside it say the same.
struct Badge: View {
    let icon: Image
    var size: CGFloat = 40
    var color = Tone.accent
    var onColor = Tone.onAccent

    var body: some View {
        icon
            .resizable()
            .scaledToFit()
            .foregroundStyle(onColor)
            .padding(size * 0.26)
            .frame(width: size, height: size)
            .ground(color, in: Cookie(), standsOut: true)
            .accessibilityHidden(true)
    }
}

// MARK: - Panels

extension View {
    /// The panel of a home-screen widget, `url` for a tap anywhere but on its own buttons and links.
    func panel(_ color: Color = Tone.panel, decor: Color? = nil, opens url: URL? = ReminderRoute.url) -> some View {
        frame(maxWidth: .infinity, maxHeight: .infinity)
            .foregroundStyle(Tone.text)
            .fittedText()
            .panelBackground(PanelBackground(color: color, decor: decor))
            .widgetURL(url)
            .arabicReminder()
    }

    /// A widget does not scroll: past this size its texts would only push one another out.
    func fittedText() -> some View { dynamicTypeSize(...DynamicTypeSize.xxLarge) }

    @ViewBuilder
    private func panelBackground(_ background: PanelBackground) -> some View {
        if #available(iOSApplicationExtension 17.0, *) {
            containerBackground(for: .widget) { background }
        } else {
            self.background(background)
        }
    }

    /// Prayer times and the tasbih follow the reader's digits; the mushaf's own are always Arabic-Indic.
    func arabicReminder(westernDigits: Bool = TasbihStore.westernDigits) -> some View {
        environment(\.layoutDirection, .rightToLeft)
            .environment(
                \.locale, Locale(identifier: westernDigits ? "ar_JO@numbers=latn" : "ar_JO@numbers=arab")
            )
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
    var body: some View {
        Message(text: "افتح آي وبيان لتحديث الأداة", symbol: "book.closed.fill")
    }
}
